package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.enums.PaymentMethod;
import com.umkm.smartpos.domain.model.ActivityItem;
import com.umkm.smartpos.domain.model.ChartPoint;
import com.umkm.smartpos.domain.model.DashboardSummary;
import com.umkm.smartpos.domain.model.PaymentSummary;
import com.umkm.smartpos.domain.model.Period;
import com.umkm.smartpos.domain.model.ProductRank;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Query agregat dashboard. Semua angka dihitung langsung dari SQLite. */
public final class DashboardRepository {

    private static final DateTimeFormatter DAY_KEY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter MONTH_KEY = DateTimeFormatter.ofPattern("yyyy-MM");

    private final DatabaseManager database;
    private final AuditRepository auditRepository;

    public DashboardRepository(DatabaseManager database) {
        this.database = database;
        this.auditRepository = new AuditRepository(database);
    }

    public DashboardSummary load(long outletId, Period period) {
        try (Connection c = database.getConnection()) {
            Totals current = totals(c, outletId, period.start(), period.end());
            Totals previous = totals(c, outletId, period.previousStart(), period.previousEnd());

            long average = current.count == 0 ? 0 : current.sales / current.count;
            int lowStock = countLowStock(c, outletId);
            ProductStats stats = productStats(c, outletId);
            List<ProductRank> top = topProducts(c, outletId, period.start(), period.end());
            List<ProductRank> slow = slowProducts(c, outletId, period.start(), period.end());
            List<PaymentSummary> payments = payments(c, outletId, period.start(), period.end());
            LocalDate chartEndDate = period.end().minusNanos(1).toLocalDate();
            List<ChartPoint> daily = dailySales(c, outletId, chartEndDate);
            List<ChartPoint> monthly = monthlySales(c, outletId, chartEndDate);
            List<ActivityItem> activity = auditRepository.findRecent(8);

            return new DashboardSummary(
                    period,
                    current.sales,
                    previous.sales,
                    current.count,
                    previous.count,
                    current.profit,
                    current.cost,
                    average,
                    lowStock,
                    stats.count(),
                    stats.quantity(),
                    stats.value(),
                    top,
                    slow,
                    payments,
                    daily,
                    monthly,
                    activity);
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memuat data dashboard", e);
        }
    }

    private Totals totals(Connection c, long outletId, java.time.LocalDateTime start,
                          java.time.LocalDateTime end) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COUNT(*) AS cnt,
                       COALESCE(SUM(total_amount), 0) AS sales,
                       COALESCE(SUM(cost_amount), 0) AS cost,
                       COALESCE(SUM(profit_amount), 0) AS profit
                FROM sales
                WHERE outlet_id = ? AND status = 'completed'
                  AND deleted_at IS NULL
                  AND created_at >= ? AND created_at < ?
                """)) {
            ps.setLong(1, outletId);
            ps.setString(2, DateTimeUtil.iso(start));
            ps.setString(3, DateTimeUtil.iso(end));
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new Totals(0, 0, 0, 0);
                }
                return new Totals(rs.getLong("cnt"), rs.getLong("sales"),
                        rs.getLong("cost"), rs.getLong("profit"));
            }
        }
    }

    private int countLowStock(Connection c, long outletId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COUNT(*) FROM products
                WHERE outlet_id = ? AND is_active = 1 AND deleted_at IS NULL
                  AND stock_quantity <= min_stock
                """)) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private ProductStats productStats(Connection c, long outletId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COUNT(*) AS cnt,
                       COALESCE(SUM(stock_quantity), 0) AS quantity,
                       COALESCE(SUM(stock_quantity * selling_price), 0) AS value
                FROM products
                WHERE outlet_id = ? AND is_active = 1 AND deleted_at IS NULL
                """)) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return new ProductStats(0, 0, 0);
                }
                return new ProductStats(rs.getLong("cnt"), rs.getLong("quantity"), rs.getLong("value"));
            }
        }
    }

    private List<ProductRank> topProducts(Connection c, long outletId,
                                          java.time.LocalDateTime start,
                                          java.time.LocalDateTime end) throws SQLException {
        List<ProductRank> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(p.name, si.product_name_snapshot) AS name,
                       SUM(si.quantity) AS qty,
                       SUM(si.subtotal - si.discount_amount) AS revenue
                FROM sale_items si
                JOIN sales s ON s.id = si.sale_id
                LEFT JOIN products p ON p.id = si.product_id
                WHERE s.outlet_id = ? AND s.status = 'completed' AND s.deleted_at IS NULL
                  AND s.created_at >= ? AND s.created_at < ?
                GROUP BY p.id, si.product_name_snapshot
                ORDER BY qty DESC, revenue DESC
                LIMIT 5
                """)) {
            ps.setLong(1, outletId);
            ps.setString(2, DateTimeUtil.iso(start));
            ps.setString(3, DateTimeUtil.iso(end));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new ProductRank(rs.getString("name"),
                            rs.getLong("qty"), rs.getLong("revenue")));
                }
            }
        }
        return result;
    }

    private List<ProductRank> slowProducts(Connection c, long outletId,
                                           java.time.LocalDateTime start,
                                           java.time.LocalDateTime end) throws SQLException {
        List<ProductRank> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT p.name AS name,
                       COALESCE(SUM(si.quantity), 0) AS qty,
                       COALESCE(SUM(si.subtotal - si.discount_amount), 0) AS revenue
                FROM products p
                LEFT JOIN sale_items si ON si.product_id = p.id
                LEFT JOIN sales s ON s.id = si.sale_id
                     AND s.status = 'completed' AND s.deleted_at IS NULL
                     AND s.created_at >= ? AND s.created_at < ?
                     AND s.outlet_id = ?
                WHERE p.outlet_id = ? AND p.is_active = 1 AND p.deleted_at IS NULL
                GROUP BY p.id
                ORDER BY qty ASC, p.name ASC
                LIMIT 5
                """)) {
            ps.setString(1, DateTimeUtil.iso(start));
            ps.setString(2, DateTimeUtil.iso(end));
            ps.setLong(3, outletId);
            ps.setLong(4, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new ProductRank(rs.getString("name"),
                            rs.getLong("qty"), rs.getLong("revenue")));
                }
            }
        }
        return result;
    }

    private List<PaymentSummary> payments(Connection c, long outletId,
                                          java.time.LocalDateTime start,
                                          java.time.LocalDateTime end) throws SQLException {
        Map<String, Long> values = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT sp.method AS method, SUM(sp.amount) AS amount
                FROM sale_payments sp
                JOIN sales s ON s.id = sp.sale_id
                WHERE s.outlet_id = ? AND s.status = 'completed' AND s.deleted_at IS NULL
                  AND s.created_at >= ? AND s.created_at < ?
                GROUP BY sp.method
                ORDER BY amount DESC
                """)) {
            ps.setLong(1, outletId);
            ps.setString(2, DateTimeUtil.iso(start));
            ps.setString(3, DateTimeUtil.iso(end));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    values.put(PaymentMethod.labelOf(rs.getString("method")), rs.getLong("amount"));
                }
            }
        }
        return values.entrySet().stream()
                .map(e -> new PaymentSummary(e.getKey(), e.getValue()))
                .toList();
    }

    private List<ChartPoint> dailySales(Connection c, long outletId, LocalDate endDate) throws SQLException {
        LocalDate start = endDate.minusDays(6);
        Map<String, Long> values = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT substr(created_at, 1, 10) AS day, SUM(total_amount) AS amount
                FROM sales
                WHERE outlet_id = ? AND status = 'completed' AND deleted_at IS NULL
                  AND created_at >= ? AND created_at < ?
                GROUP BY day
                """)) {
            ps.setLong(1, outletId);
            ps.setString(2, DateTimeUtil.iso(start.atStartOfDay()));
            ps.setString(3, DateTimeUtil.iso(endDate.plusDays(1).atStartOfDay()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    values.put(rs.getString("day"), rs.getLong("amount"));
                }
            }
        }
        List<ChartPoint> result = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate day = start.plusDays(i);
            String key = day.format(DAY_KEY);
            result.add(new ChartPoint(day.format(DAY_LABEL), values.getOrDefault(key, 0L)));
        }
        return result;
    }

    private List<ChartPoint> monthlySales(Connection c, long outletId, LocalDate endDate) throws SQLException {
        YearMonth endMonth = YearMonth.from(endDate);
        Map<String, Long> values = new LinkedHashMap<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT substr(created_at, 1, 7) AS month, SUM(total_amount) AS amount
                FROM sales
                WHERE outlet_id = ? AND status = 'completed' AND deleted_at IS NULL
                  AND created_at >= ? AND created_at < ?
                GROUP BY month
                """)) {
            ps.setLong(1, outletId);
            ps.setString(2, DateTimeUtil.iso(endMonth.minusMonths(11).atDay(1).atStartOfDay()));
            ps.setString(3, DateTimeUtil.iso(endMonth.plusMonths(1).atDay(1).atStartOfDay()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    values.put(rs.getString("month"), rs.getLong("amount"));
                }
            }
        }
        List<ChartPoint> result = new ArrayList<>();
        for (int i = 11; i >= 0; i--) {
            YearMonth month = endMonth.minusMonths(i);
            String key = month.format(MONTH_KEY);
            result.add(new ChartPoint(month.format(DateTimeUtil.MONTH_YEAR),
                    values.getOrDefault(key, 0L)));
        }
        return result;
    }

    private record Totals(long count, long sales, long cost, long profit) {
    }

    private record ProductStats(long count, long quantity, long value) {
    }
}
