package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Purchase;
import com.umkm.smartpos.domain.model.PurchaseDetail;
import com.umkm.smartpos.domain.model.PurchaseItem;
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

/** Data access pesanan pembelian dan penerimaannya. */
public final class PurchaseRepository {

    private final DatabaseManager database;

    public PurchaseRepository(DatabaseManager database) {
        this.database = database;
    }

    public Optional<PurchaseDetail> findById(long id) {
        try (Connection c = database.getConnection()) {
            Optional<Purchase> purchase = findPurchase(c, id);
            if (purchase.isEmpty()) {
                return Optional.empty();
            }
            return Optional.of(new PurchaseDetail(purchase.orElseThrow(), findItems(c, id)));
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca pembelian id=" + id, e);
        }
    }

    public List<PurchaseDetail> findAll(long outletId, int limit) {
        List<PurchaseDetail> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id FROM purchases WHERE outlet_id = ? AND deleted_at IS NULL
                     ORDER BY created_at DESC, id DESC LIMIT ?
                     """)) {
            ps.setLong(1, outletId);
            ps.setInt(2, Math.max(1, Math.min(limit, 500)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    findById(rs.getLong(1)).ifPresent(result::add);
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar pembelian", e);
        }
    }

    public long create(Connection c, Purchase purchase, List<PurchaseItem> items, long actorId)
            throws SQLException {
        String now = DateTimeUtil.isoNow();
        long id;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO purchases(outlet_id, supplier_id, purchase_no, order_date, status,
                                      payment_status, payment_term_days, subtotal, additional_cost,
                                      discount_amount, tax_amount, total_amount, paid_amount, notes,
                                      created_by, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'draft', 'unpaid', ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setLong(index++, purchase.outletId());
            ps.setLong(index++, purchase.supplierId());
            ps.setString(index++, purchase.purchaseNo());
            ps.setString(index++, purchase.orderDate());
            ps.setInt(index++, purchase.paymentTermDays());
            ps.setLong(index++, purchase.subtotal());
            ps.setLong(index++, purchase.additionalCost());
            ps.setLong(index++, purchase.discountAmount());
            ps.setLong(index++, purchase.taxAmount());
            ps.setLong(index++, purchase.totalAmount());
            ps.setString(index++, purchase.notes());
            ps.setLong(index++, actorId);
            ps.setString(index++, now);
            ps.setString(index, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key pembelian tidak tersedia");
                }
                id = keys.getLong(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO purchase_items(purchase_id, product_id, variant_id, unit_id,
                                           quantity_ordered, quantity_received, unit_cost,
                                           discount_amount, tax_amount, subtotal, batch_no,
                                           expiry_date, created_at)
                VALUES (?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            for (PurchaseItem item : items) {
                int index = 1;
                ps.setLong(index++, id);
                ps.setLong(index++, item.productId());
                setNullableLong(ps, index++, item.variantId());
                ps.setLong(index++, item.unitId());
                ps.setLong(index++, item.quantityOrdered());
                ps.setLong(index++, item.unitCost());
                ps.setLong(index++, item.discountAmount());
                ps.setLong(index++, item.taxAmount());
                ps.setLong(index++, item.subtotal());
                ps.setString(index++, item.batchNo());
                ps.setString(index++, item.expiryDate());
                ps.setString(index, now);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return id;
    }

    public void recordReceipt(Connection c, long itemId, long quantity) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE purchase_items
                SET quantity_received = quantity_received + ?,
                    subtotal = (quantity_received + ?) * unit_cost - discount_amount + tax_amount
                WHERE id = ? AND quantity_received + ? <= quantity_ordered
                """)) {
            ps.setLong(1, quantity);
            ps.setLong(2, quantity);
            ps.setLong(3, itemId);
            ps.setLong(4, quantity);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException("Jumlah terima melebihi jumlah pesan.");
            }
        }
    }

    public void updateStatus(Connection c, long purchaseId, String status) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE purchases SET status = ?, received_date = CASE WHEN ? = 'received'
                       THEN date('now') ELSE received_date END, updated_at = ? WHERE id = ?
                """)) {
            ps.setString(1, status);
            ps.setString(2, status);
            ps.setString(3, DateTimeUtil.isoNow());
            ps.setLong(4, purchaseId);
            ps.executeUpdate();
        }
    }

    public String nextPurchaseNo(Connection c, String datePrefix) throws SQLException {
        String prefix = "PO/" + datePrefix + "/";
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(CAST(substr(purchase_no, ?) AS INTEGER)), 0) + 1
                FROM purchases WHERE purchase_no LIKE ?
                """)) {
            ps.setInt(1, prefix.length() + 1);
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                long seq = rs.next() ? rs.getLong(1) : 1;
                return prefix + String.format("%04d", seq);
            }
        }
    }

    private Optional<Purchase> findPurchase(Connection c, long id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT id, outlet_id, supplier_id, purchase_no, order_date, received_date, status,
                       payment_status, payment_term_days, subtotal, additional_cost, discount_amount,
                       tax_amount, total_amount, paid_amount, notes, created_at, updated_at
                FROM purchases WHERE id = ? AND deleted_at IS NULL
                """)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Purchase(
                        rs.getLong("id"), rs.getLong("outlet_id"), rs.getLong("supplier_id"),
                        rs.getString("purchase_no"), rs.getString("order_date"),
                        rs.getString("received_date"), rs.getString("status"),
                        rs.getString("payment_status"), rs.getInt("payment_term_days"),
                        rs.getLong("subtotal"), rs.getLong("additional_cost"),
                        rs.getLong("discount_amount"), rs.getLong("tax_amount"),
                        rs.getLong("total_amount"), rs.getLong("paid_amount"),
                        rs.getString("notes"), rs.getString("created_at"),
                        rs.getString("updated_at")));
            }
        }
    }

    private List<PurchaseItem> findItems(Connection c, long purchaseId) throws SQLException {
        List<PurchaseItem> items = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT id, purchase_id, product_id, variant_id, unit_id, quantity_ordered,
                       quantity_received, unit_cost, discount_amount, tax_amount, subtotal,
                       batch_no, expiry_date
                FROM purchase_items WHERE purchase_id = ? ORDER BY id
                """)) {
            ps.setLong(1, purchaseId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new PurchaseItem(
                            rs.getLong("id"), rs.getLong("purchase_id"), rs.getLong("product_id"),
                            (Long) rs.getObject("variant_id"), rs.getLong("unit_id"),
                            rs.getLong("quantity_ordered"), rs.getLong("quantity_received"),
                            rs.getLong("unit_cost"), rs.getLong("discount_amount"),
                            rs.getLong("tax_amount"), rs.getLong("subtotal"),
                            rs.getString("batch_no"), rs.getString("expiry_date")));
                }
            }
            return items;
        }
    }

    private static void setNullableLong(PreparedStatement ps, int index, Long value)
            throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setLong(index, value);
        }
    }
}
