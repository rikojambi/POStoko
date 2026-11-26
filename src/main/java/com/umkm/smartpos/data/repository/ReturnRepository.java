package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.SaleReturn;
import com.umkm.smartpos.domain.model.SaleReturnItem;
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

/** Data access retur penjualan. */
public final class ReturnRepository {

    private final DatabaseManager database;

    public ReturnRepository(DatabaseManager database) {
        this.database = database;
    }

    public long create(Connection c, SaleReturn retur, List<SaleReturnItem> items)
            throws SQLException {
        String now = DateTimeUtil.isoNow();
        long id;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sale_returns(sale_id, outlet_id, return_no, customer_id, processed_by,
                                         reason, refund_amount, restock_amount, status,
                                         created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'pending', ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setLong(index++, retur.saleId());
            ps.setLong(index++, retur.outletId());
            ps.setString(index++, retur.returnNo());
            setNullableLong(ps, index++, retur.customerId());
            ps.setLong(index++, retur.processedBy());
            ps.setString(index++, retur.reason());
            ps.setLong(index++, retur.refundAmount());
            ps.setLong(index++, retur.restockAmount());
            ps.setString(index++, now);
            ps.setString(index, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key retur tidak tersedia");
                }
                id = keys.getLong(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO sale_return_items(return_id, sale_item_id, quantity, condition,
                                              refund_amount, restocked_quantity, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            for (SaleReturnItem item : items) {
                int index = 1;
                ps.setLong(index++, id);
                ps.setLong(index++, item.saleItemId());
                ps.setLong(index++, item.quantity());
                ps.setString(index++, item.condition());
                ps.setLong(index++, item.refundAmount());
                ps.setLong(index++, item.restockedQuantity());
                ps.setString(index, now);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return id;
    }

    public List<SaleReturn> findAll(long outletId) {
        List<SaleReturn> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, sale_id, outlet_id, return_no, customer_id, processed_by,
                            supervisor_id, reason, refund_amount, restock_amount, status,
                            approved_by, approved_at, created_at, updated_at
                     FROM sale_returns WHERE outlet_id = ? ORDER BY created_at DESC, id DESC LIMIT 200
                     """)) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar retur", e);
        }
    }

    public Optional<SaleReturn> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, sale_id, outlet_id, return_no, customer_id, processed_by,
                            supervisor_id, reason, refund_amount, restock_amount, status,
                            approved_by, approved_at, created_at, updated_at
                     FROM sale_returns WHERE id = ?
                     """)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca retur id=" + id, e);
        }
    }

    public List<SaleReturnItem> findItems(long returnId) {
        List<SaleReturnItem> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, return_id, sale_item_id, quantity, condition, refund_amount,
                            restocked_quantity, created_at
                     FROM sale_return_items WHERE return_id = ? ORDER BY id
                     """)) {
            ps.setLong(1, returnId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new SaleReturnItem(
                            rs.getLong("id"), rs.getLong("return_id"), rs.getLong("sale_item_id"),
                            rs.getLong("quantity"), rs.getString("condition"),
                            rs.getLong("refund_amount"), rs.getLong("restocked_quantity"),
                            rs.getString("created_at")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca baris retur", e);
        }
    }

    public void markRestocked(Connection c, long itemId, long quantity) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE sale_return_items SET restocked_quantity = ? WHERE id = ?
                """)) {
            ps.setLong(1, quantity);
            ps.setLong(2, itemId);
            ps.executeUpdate();
        }
    }

    public void approve(Connection c, long returnId, long approverId, String now)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE sale_returns SET status = 'completed', approved_by = ?, approved_at = ?,
                                        updated_at = ? WHERE id = ? AND status = 'pending'
                """)) {
            ps.setLong(1, approverId);
            ps.setString(2, now);
            ps.setString(3, now);
            ps.setLong(4, returnId);
            if (ps.executeUpdate() == 0) {
                throw new IllegalStateException("Retur sudah diproses atau tidak ditemukan.");
            }
        }
    }

    public long returnedQuantity(Connection c, long saleItemId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(SUM(quantity), 0) FROM sale_return_items WHERE sale_item_id = ?
                """)) {
            ps.setLong(1, saleItemId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        }
    }

    public String nextReturnNo(Connection c, String datePrefix) throws SQLException {
        String prefix = "RET/" + datePrefix + "/";
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(CAST(substr(return_no, ?) AS INTEGER)), 0) + 1
                FROM sale_returns WHERE return_no LIKE ?
                """)) {
            ps.setInt(1, prefix.length() + 1);
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                return prefix + String.format("%04d", rs.next() ? rs.getLong(1) : 1);
            }
        }
    }

    private static SaleReturn map(ResultSet rs) throws SQLException {
        return new SaleReturn(
                rs.getLong("id"), rs.getLong("sale_id"), rs.getLong("outlet_id"),
                rs.getString("return_no"), nullableLong(rs, "customer_id"),
                rs.getLong("processed_by"), nullableLong(rs, "supervisor_id"),
                rs.getString("reason"), rs.getLong("refund_amount"), rs.getLong("restock_amount"),
                rs.getString("status"), nullableLong(rs, "approved_by"),
                rs.getString("approved_at"), rs.getString("created_at"), rs.getString("updated_at"));
    }

    private static Long nullableLong(ResultSet rs, String column) throws SQLException {
        Object value = rs.getObject(column);
        return value == null ? null : ((Number) value).longValue();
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
