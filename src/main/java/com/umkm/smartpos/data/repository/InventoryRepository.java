package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.StockBalanceRow;
import com.umkm.smartpos.domain.model.StockMovement;
import com.umkm.smartpos.domain.model.StockOpname;
import com.umkm.smartpos.domain.model.StockOpnameItem;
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

/** Data access laporan stok, ledger pergerakan, dan hitungan fisik (opname). */
public final class InventoryRepository {

    private final DatabaseManager database;

    public InventoryRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<StockBalanceRow> stockReport(long outletId) {
        List<StockBalanceRow> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT p.id AS product_id, v.id AS variant_id, p.name AS product_name,
                            COALESCE(v.sku, p.sku) AS sku, u.code AS unit_code,
                            COALESCE((SELECT SUM(sb.quantity) FROM stock_balances sb
                                      WHERE sb.product_id = p.id
                                        AND IFNULL(sb.variant_id, 0) = IFNULL(v.id, 0)),
                                     v.stock_quantity, p.stock_quantity, 0) AS quantity,
                            COALESCE(v.min_stock, p.min_stock, 0) AS min_stock,
                            COALESCE(v.purchase_price, p.purchase_price, 0) AS purchase_price,
                            COALESCE(v.selling_price, p.selling_price, 0) AS selling_price
                     FROM products p
                     LEFT JOIN product_variants v ON v.product_id = p.id AND v.deleted_at IS NULL
                     LEFT JOIN units u ON u.id = p.unit_id
                     WHERE p.outlet_id = ? AND p.deleted_at IS NULL AND p.is_active = 1
                     ORDER BY p.name COLLATE NOCASE, v.name COLLATE NOCASE
                     """)) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new StockBalanceRow(
                            rs.getLong("product_id"), nullableLong(rs, "variant_id"),
                            rs.getString("product_name"), rs.getString("sku"),
                            rs.getString("unit_code"), rs.getLong("quantity"),
                            rs.getLong("min_stock"), rs.getLong("purchase_price"),
                            rs.getLong("selling_price")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca laporan stok", e);
        }
    }

    public List<StockMovement> movements(long outletId, Long productId, int limit) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, outlet_id, warehouse_id, product_id, variant_id, movement_type, quantity,
                       balance_after, reference_type, reference_id, reason, batch_no, expiry_date,
                       performed_by, created_at
                FROM stock_movements WHERE outlet_id = ?
                """);
        if (productId != null) {
            sql.append(" AND product_id = ?");
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        List<StockMovement> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            ps.setLong(1, outletId);
            int index = 2;
            if (productId != null) {
                ps.setLong(index++, productId);
            }
            ps.setInt(index, Math.max(1, Math.min(limit, 500)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new StockMovement(
                            rs.getLong("id"), rs.getLong("outlet_id"),
                            nullableLong(rs, "warehouse_id"), rs.getLong("product_id"),
                            nullableLong(rs, "variant_id"), rs.getString("movement_type"),
                            rs.getLong("quantity"), rs.getLong("balance_after"),
                            rs.getString("reference_type"), nullableLong(rs, "reference_id"),
                            rs.getString("reason"), rs.getString("batch_no"),
                            rs.getString("expiry_date"), nullableLong(rs, "performed_by"),
                            rs.getString("created_at")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca ledger stok", e);
        }
    }

    public List<StockOpname> opnames(long outletId) {
        List<StockOpname> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, outlet_id, warehouse_id, opname_no, opname_date, status, notes,
                            created_at, updated_at
                     FROM stock_opname WHERE outlet_id = ? ORDER BY created_at DESC, id DESC LIMIT 200
                     """)) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapOpname(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar opname", e);
        }
    }

    public Optional<StockOpname> findOpname(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, outlet_id, warehouse_id, opname_no, opname_date, status, notes,
                            created_at, updated_at FROM stock_opname WHERE id = ?
                     """)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapOpname(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca opname id=" + id, e);
        }
    }

    public List<StockOpnameItem> findOpnameItems(long opnameId) {
        List<StockOpnameItem> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, opname_id, product_id, variant_id, system_quantity, actual_quantity,
                            difference, notes FROM stock_opname_items WHERE opname_id = ? ORDER BY id
                     """)) {
            ps.setLong(1, opnameId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new StockOpnameItem(
                            rs.getLong("id"), rs.getLong("opname_id"), rs.getLong("product_id"),
                            nullableLong(rs, "variant_id"), rs.getLong("system_quantity"),
                            rs.getLong("actual_quantity"), rs.getLong("difference"),
                            rs.getString("notes")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca baris opname", e);
        }
    }

    public long saveOpname(Connection c, StockOpname opname, List<StockOpnameItem> items,
                           long actorId) throws SQLException {
        String now = DateTimeUtil.isoNow();
        long id;
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO stock_opname(outlet_id, warehouse_id, opname_no, opname_date, status,
                                         notes, created_by, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'draft', ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            int index = 1;
            ps.setLong(index++, opname.outletId());
            setNullableLong(ps, index++, opname.warehouseId());
            ps.setString(index++, opname.opnameNo());
            ps.setString(index++, opname.opnameDate());
            ps.setString(index++, opname.notes());
            ps.setLong(index++, actorId);
            ps.setString(index++, now);
            ps.setString(index, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key opname tidak tersedia");
                }
                id = keys.getLong(1);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO stock_opname_items(opname_id, product_id, variant_id, system_quantity,
                                               actual_quantity, difference, notes)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """)) {
            for (StockOpnameItem item : items) {
                int index = 1;
                ps.setLong(index++, id);
                ps.setLong(index++, item.productId());
                setNullableLong(ps, index++, item.variantId());
                ps.setLong(index++, item.systemQuantity());
                ps.setLong(index++, item.actualQuantity());
                ps.setLong(index++, item.difference());
                ps.setString(index, item.notes());
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return id;
    }

    public void updateDifference(Connection c, long itemId, long difference) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE stock_opname_items SET difference = ? WHERE id = ?
                """)) {
            ps.setLong(1, difference);
            ps.setLong(2, itemId);
            ps.executeUpdate();
        }
    }

    public void completeOpname(Connection c, long opnameId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE stock_opname SET status = 'completed', updated_at = ? WHERE id = ?
                """)) {
            ps.setString(1, DateTimeUtil.isoNow());
            ps.setLong(2, opnameId);
            ps.executeUpdate();
        }
    }

    public String nextOpnameNo(Connection c, String datePrefix) throws SQLException {
        String prefix = "OP/" + datePrefix + "/";
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(MAX(CAST(substr(opname_no, ?) AS INTEGER)), 0) + 1
                FROM stock_opname WHERE opname_no LIKE ?
                """)) {
            ps.setInt(1, prefix.length() + 1);
            ps.setString(2, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                return prefix + String.format("%04d", rs.next() ? rs.getLong(1) : 1);
            }
        }
    }

    private static StockOpname mapOpname(ResultSet rs) throws SQLException {
        return new StockOpname(
                rs.getLong("id"), rs.getLong("outlet_id"), nullableLong(rs, "warehouse_id"),
                rs.getString("opname_no"), rs.getString("opname_date"), rs.getString("status"),
                rs.getString("notes"), rs.getString("created_at"), rs.getString("updated_at"));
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
