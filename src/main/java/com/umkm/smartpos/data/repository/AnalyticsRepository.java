package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.HourlySalesPoint;
import com.umkm.smartpos.domain.model.ProductSignal;
import com.umkm.smartpos.domain.model.SalesTrendPoint;
import com.umkm.smartpos.domain.model.TopProductRow;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Data access analitik: semua angka diambil dari transaksi dan master produk SQLite. */
public final class AnalyticsRepository {

    private final DatabaseManager database;

    public AnalyticsRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<SalesTrendPoint> dailySales(long outletId, String fromDate, String toDate) {
        return trend("""
                SELECT date(created_at) AS periode, SUM(total_amount) AS jumlah, COUNT(*) AS trx
                FROM sales WHERE outlet_id = ? AND status = 'completed' AND deleted_at IS NULL
                  AND date(created_at) >= ? AND date(created_at) <= ?
                GROUP BY date(created_at) ORDER BY periode
                """, outletId, fromDate, toDate);
    }

    public List<SalesTrendPoint> monthlySales(long outletId, int months) {
        String sql = """
                SELECT substr(created_at, 1, 7) AS periode, SUM(total_amount) AS jumlah,
                       COUNT(*) AS trx
                FROM sales WHERE outlet_id = ? AND status = 'completed' AND deleted_at IS NULL
                  AND created_at >= date('now', ?)
                GROUP BY substr(created_at, 1, 7) ORDER BY periode
                """;
        List<SalesTrendPoint> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, outletId);
            ps.setString(2, "-" + Math.max(1, months) + " months");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new SalesTrendPoint(rs.getString("periode"), rs.getLong("jumlah"),
                            rs.getLong("trx")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca tren penjualan bulanan", e);
        }
    }

    public List<TopProductRow> topProducts(long outletId, String fromDate, String toDate, int limit) {
        String sql = """
                SELECT si.product_id, MAX(si.product_name_snapshot) AS nama,
                       MAX(si.sku_snapshot) AS sku, SUM(si.quantity) AS qty,
                       SUM(si.subtotal) AS omzet, SUM(si.subtotal - si.cost_amount) AS laba
                FROM sale_items si JOIN sales s ON s.id = si.sale_id
                WHERE s.outlet_id = ? AND s.status = 'completed' AND s.deleted_at IS NULL
                  AND si.product_id IS NOT NULL AND date(s.created_at) >= ?
                  AND date(s.created_at) <= ?
                GROUP BY si.product_id ORDER BY qty DESC, omzet DESC LIMIT ?
                """;
        List<TopProductRow> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, outletId);
            ps.setString(2, fromDate);
            ps.setString(3, toDate);
            ps.setInt(4, Math.max(1, Math.min(limit, 100)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new TopProductRow(rs.getLong("product_id"), rs.getString("nama"),
                            rs.getString("sku"), rs.getLong("qty"), rs.getLong("omzet"),
                            rs.getLong("laba")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca produk terlaris", e);
        }
    }

    public List<HourlySalesPoint> hourlySales(long outletId, String fromDate, String toDate) {
        String sql = """
                SELECT CAST(strftime('%H', created_at) AS INTEGER) AS jam,
                       SUM(total_amount) AS jumlah, COUNT(*) AS trx
                FROM sales WHERE outlet_id = ? AND status = 'completed' AND deleted_at IS NULL
                  AND date(created_at) >= ? AND date(created_at) <= ?
                GROUP BY jam ORDER BY jam
                """;
        List<HourlySalesPoint> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, outletId);
            ps.setString(2, fromDate);
            ps.setString(3, toDate);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new HourlySalesPoint(rs.getInt("jam"), rs.getLong("jumlah"),
                            rs.getLong("trx")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca penjualan per jam", e);
        }
    }

    public List<ProductSignal> productSignals(long outletId, String fromDate, String toDate,
                                              SignalType type) {
        String condition = type == SignalType.LOW_STOCK
                ? " HAVING p.min_stock > 0 AND p.stock_quantity <= p.min_stock"
                : " HAVING SUM(CASE WHEN s.id IS NOT NULL THEN si.quantity ELSE 0 END) = 0 "
                        + "AND p.stock_quantity > 0";
        String sql = "SELECT p.id, p.sku, p.name, p.stock_quantity, p.min_stock, "
                + "SUM(CASE WHEN s.id IS NOT NULL THEN si.quantity ELSE 0 END) AS sold, "
                + "SUM(CASE WHEN s.id IS NOT NULL THEN si.subtotal ELSE 0 END) AS omzet "
                + "FROM products p "
                + "LEFT JOIN sale_items si ON si.product_id = p.id "
                + "LEFT JOIN sales s ON s.id = si.sale_id AND s.status = 'completed' "
                + "AND s.deleted_at IS NULL AND date(s.created_at) >= ? AND date(s.created_at) <= ? "
                + "WHERE p.outlet_id = ? AND p.deleted_at IS NULL AND p.is_active = 1 "
                + "GROUP BY p.id" + condition
                + " ORDER BY sold DESC, p.stock_quantity ASC LIMIT 50";
        List<ProductSignal> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, fromDate);
            ps.setString(2, toDate);
            ps.setLong(3, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new ProductSignal(rs.getLong("id"), rs.getString("sku"),
                            rs.getString("name"), rs.getLong("stock_quantity"),
                            rs.getLong("min_stock"), rs.getLong("sold"), rs.getLong("omzet")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca sinyal produk", e);
        }
    }

    private List<SalesTrendPoint> trend(String sql, long outletId, String fromDate, String toDate) {
        List<SalesTrendPoint> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, outletId);
            ps.setString(2, fromDate);
            ps.setString(3, toDate);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new SalesTrendPoint(rs.getString("periode"), rs.getLong("jumlah"),
                            rs.getLong("trx")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca tren penjualan", e);
        }
    }

    public enum SignalType {
        LOW_STOCK,
        SLOW_MOVING
    }
}
