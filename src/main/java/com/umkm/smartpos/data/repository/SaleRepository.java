package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Sale;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleHold;
import com.umkm.smartpos.domain.model.SaleItem;
import com.umkm.smartpos.domain.model.SalePayment;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access transaksi kasir, riwayat, pembayaran, dan keranjang tertunda. */
public final class SaleRepository {

    private static final String SELECT_SALE = """
            SELECT id, outlet_id, invoice_no, customer_id, cashier_id, shift_id, subtotal,
                   discount_amount, tax_amount, rounding_amount, total_amount, cost_amount,
                   profit_amount, status, notes, idempotency_key, created_at, updated_at
            FROM sales WHERE deleted_at IS NULL
            """;

    private static final String SELECT_HOLD = """
            SELECT id, outlet_id, cashier_id, hold_no, cart_json, customer_id, notes,
                   status, expires_at, created_at, updated_at
            FROM sale_holds WHERE 1 = 1
            """;

    private final DatabaseManager database;

    public SaleRepository(DatabaseManager database) {
        this.database = database;
    }

    public Optional<SaleDetail> findById(long saleId) {
        try (Connection c = database.getConnection()) {
            return findById(c, saleId);
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca transaksi id=" + saleId, e);
        }
    }

    public Optional<SaleDetail> findById(Connection c, long saleId) throws SQLException {
        Optional<Sale> sale = findSaleBy(c, SELECT_SALE + " AND id = ?", saleId);
        if (sale.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(detail(c, sale.orElseThrow()));
    }

    public boolean existsIdempotencyKey(Connection c, String key) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT 1 FROM sales WHERE idempotency_key = ? LIMIT 1")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Optional<SaleDetail> findByIdempotencyKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        try (Connection c = database.getConnection()) {
            Optional<Sale> sale = findSaleBy(c, SELECT_SALE + " AND idempotency_key = ?", key.trim());
            if (sale.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(detail(c, sale.orElseThrow()));
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa kunci transaksi", e);
        }
    }

    public List<SaleDetail> findRecent(long outletId, String search, int limit) {
        StringBuilder sql = new StringBuilder(SELECT_SALE).append(" AND outlet_id = ?");
        boolean hasSearch = search != null && !search.isBlank();
        if (hasSearch) {
            sql.append(" AND (invoice_no LIKE ? OR COALESCE(notes, '') LIKE ?)");
        }
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT ?");
        List<SaleDetail> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int index = 1;
            ps.setLong(index++, outletId);
            if (hasSearch) {
                String like = "%" + search.trim() + "%";
                ps.setString(index++, like);
                ps.setString(index++, like);
            }
            ps.setInt(index, Math.max(1, Math.min(limit, 500)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(detail(c, mapSale(rs)));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca riwayat transaksi", e);
        }
    }

    public String nextInvoiceNo(Connection c, String datePrefix, String format) throws SQLException {
        String template = format == null || format.isBlank() ? "INV/{yyyyMMdd}/{seq}" : format;
        String invoice = template.replace("{yyyyMMdd}", datePrefix);
        String prefix = invoice.replace("{seq}", "");
        long sequence = 1;
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(CAST(substr(invoice_no, ?) AS INTEGER)), 0) + 1
                FROM sales WHERE invoice_no LIKE ?
                """)) {
            ps.setInt(1, prefix.length() + 1);
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    sequence = rs.getLong(1);
                }
            }
        }
        String candidate = invoice.replace("{seq}", String.format("%04d", sequence));
        for (int attempt = 0; attempt < 20; attempt++) {
            if (!existsInvoice(c, candidate)) {
                return candidate;
            }
            sequence++;
            candidate = invoice.replace("{seq}", String.format("%04d", sequence));
        }
        throw new SQLException("Nomor faktur tidak dapat dibuat.");
    }

    public long create(Connection c, Sale sale, List<SaleItem> items, List<PaymentInput> payments)
            throws SQLException {
        String now = DateTimeUtil.isoNow();
        long saleId;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sales(outlet_id, invoice_no, customer_id, cashier_id, shift_id, subtotal,
                                  discount_amount, tax_amount, rounding_amount, total_amount,
                                  cost_amount, profit_amount, status, notes, idempotency_key,
                                  created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'completed', ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setLong(index++, sale.outletId());
            ps.setString(index++, sale.invoiceNo());
            setNullableLong(ps, index++, sale.customerId());
            ps.setLong(index++, sale.cashierId());
            setNullableLong(ps, index++, sale.shiftId());
            ps.setLong(index++, sale.subtotal());
            ps.setLong(index++, sale.discountAmount());
            ps.setLong(index++, sale.taxAmount());
            ps.setLong(index++, sale.roundingAmount());
            ps.setLong(index++, sale.totalAmount());
            ps.setLong(index++, sale.costAmount());
            ps.setLong(index++, sale.profitAmount());
            ps.setString(index++, sale.notes());
            ps.setString(index++, sale.idempotencyKey());
            ps.setString(index++, now);
            ps.setString(index, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key transaksi tidak tersedia");
                }
                saleId = keys.getLong(1);
            }
        }

        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sale_items(sale_id, product_id, variant_id, product_name_snapshot,
                                       sku_snapshot, quantity, unit_id, unit_price, discount_amount,
                                       tax_amount, subtotal, cost_amount, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            for (SaleItem item : items) {
                int index = 1;
                ps.setLong(index++, saleId);
                ps.setLong(index++, item.productId());
                setNullableLong(ps, index++, item.variantId());
                ps.setString(index++, item.productNameSnapshot());
                ps.setString(index++, item.skuSnapshot());
                ps.setLong(index++, item.quantity());
                setNullableLong(ps, index++, item.unitId());
                ps.setLong(index++, item.unitPrice());
                ps.setLong(index++, item.discountAmount());
                ps.setLong(index++, item.taxAmount());
                ps.setLong(index++, item.subtotal());
                ps.setLong(index++, item.costAmount());
                ps.setString(index, now);
                ps.addBatch();
            }
            ps.executeBatch();
        }

        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sale_payments(sale_id, method, amount, reference_no, paid_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            for (PaymentInput payment : payments) {
                ps.setLong(1, saleId);
                ps.setString(2, payment.method());
                ps.setLong(3, payment.amount());
                ps.setString(4, payment.referenceNo());
                ps.setString(5, now);
                ps.setString(6, now);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return saleId;
    }

    public List<SaleHold> findHolds(long outletId, long cashierId) {
        List<SaleHold> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_HOLD
                     + " AND outlet_id = ? AND cashier_id = ? AND status = 'held'"
                     + " ORDER BY created_at DESC")) {
            ps.setLong(1, outletId);
            ps.setLong(2, cashierId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapHold(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca keranjang tertunda", e);
        }
    }

    public Optional<SaleHold> findHoldById(long holdId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT_HOLD + " AND id = ?")) {
            ps.setLong(1, holdId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapHold(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca keranjang tertunda id=" + holdId, e);
        }
    }

    public long saveHold(Connection c, SaleHold hold) throws SQLException {
        String now = DateTimeUtil.isoNow();
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sale_holds(outlet_id, cashier_id, hold_no, cart_json, customer_id,
                                       notes, status, expires_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, 'held', ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setLong(index++, hold.outletId());
            ps.setLong(index++, hold.cashierId());
            ps.setString(index++, hold.holdNo());
            ps.setString(index++, hold.cartJson());
            setNullableLong(ps, index++, hold.customerId());
            ps.setString(index++, hold.notes());
            ps.setString(index++, hold.expiresAt());
            ps.setString(index++, now);
            ps.setString(index, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key hold tidak tersedia");
                }
                return keys.getLong(1);
            }
        }
    }

    public void setHoldStatus(Connection c, long holdId, String status) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE sale_holds SET status = ?, updated_at = ? WHERE id = ?
                """)) {
            ps.setString(1, status);
            ps.setString(2, DateTimeUtil.isoNow());
            ps.setLong(3, holdId);
            ps.executeUpdate();
        }
    }

    public String nextHoldNo(Connection c, String datePrefix) throws SQLException {
        long sequence = 1;
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(CAST(substr(hold_no, ?) AS INTEGER)), 0) + 1
                FROM sale_holds WHERE hold_no LIKE ?
                """)) {
            String prefix = "HOLD/" + datePrefix + "/";
            ps.setInt(1, prefix.length() + 1);
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    sequence = rs.getLong(1);
                }
            }
            return prefix + String.format("%04d", sequence);
        }
    }

    private Optional<Sale> findSaleBy(Connection c, String sql, Object parameter) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (parameter instanceof Long value) {
                ps.setLong(1, value);
            } else {
                ps.setString(1, String.valueOf(parameter));
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapSale(rs)) : Optional.empty();
            }
        }
    }

    private boolean existsInvoice(Connection c, String invoice) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM sales WHERE invoice_no = ?")) {
            ps.setString(1, invoice);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private SaleDetail detail(Connection c, Sale sale) throws SQLException {
        List<SaleItem> items = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT id, sale_id, product_id, variant_id, product_name_snapshot, sku_snapshot,
                       quantity, unit_id, unit_price, discount_amount, tax_amount, subtotal,
                       cost_amount, created_at
                FROM sale_items WHERE sale_id = ? ORDER BY id
                """)) {
            ps.setLong(1, sale.id());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new SaleItem(
                            rs.getLong("id"), rs.getLong("sale_id"),
                            nullableLong(rs, "product_id"), nullableLong(rs, "variant_id"),
                            rs.getString("product_name_snapshot"), rs.getString("sku_snapshot"),
                            rs.getLong("quantity"), nullableLong(rs, "unit_id"),
                            rs.getLong("unit_price"), rs.getLong("discount_amount"),
                            rs.getLong("tax_amount"), rs.getLong("subtotal"),
                            rs.getLong("cost_amount"), rs.getString("created_at")));
                }
            }
        }
        List<SalePayment> payments = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT id, sale_id, method, amount, reference_no, paid_at, created_at
                FROM sale_payments WHERE sale_id = ? ORDER BY id
                """)) {
            ps.setLong(1, sale.id());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    payments.add(new SalePayment(
                            rs.getLong("id"), rs.getLong("sale_id"), rs.getString("method"),
                            rs.getLong("amount"), rs.getString("reference_no"),
                            rs.getString("paid_at"), rs.getString("created_at")));
                }
            }
        }
        return new SaleDetail(sale, items, payments);
    }

    private Sale mapSale(ResultSet rs) throws SQLException {
        return new Sale(
                rs.getLong("id"), rs.getLong("outlet_id"), rs.getString("invoice_no"),
                nullableLong(rs, "customer_id"), rs.getLong("cashier_id"),
                nullableLong(rs, "shift_id"), rs.getLong("subtotal"),
                rs.getLong("discount_amount"), rs.getLong("tax_amount"),
                rs.getLong("rounding_amount"), rs.getLong("total_amount"),
                rs.getLong("cost_amount"), rs.getLong("profit_amount"),
                rs.getString("status"), rs.getString("notes"), rs.getString("idempotency_key"),
                rs.getString("created_at"), rs.getString("updated_at"));
    }

    private SaleHold mapHold(ResultSet rs) throws SQLException {
        return new SaleHold(
                rs.getLong("id"), rs.getLong("outlet_id"), rs.getLong("cashier_id"),
                rs.getString("hold_no"), rs.getString("cart_json"),
                nullableLong(rs, "customer_id"), rs.getString("notes"), rs.getString("status"),
                rs.getString("expires_at"), rs.getString("created_at"), rs.getString("updated_at"));
    }

    private static Long nullableLong(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).longValue();
    }

    private static void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setLong(index, value);
        }
    }
}
