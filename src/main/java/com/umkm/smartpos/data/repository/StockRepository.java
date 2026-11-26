package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;

/**
 * Ledger stok. Seluruh perubahan kuantitas lewat stock_movements dan stock_balances;
 * kolom stock_quantity pada products/product_variants hanya cache tampilan.
 */
public final class StockRepository {

    private final DatabaseManager database;

    public StockRepository(DatabaseManager database) {
        this.database = database;
    }

    /** Mengubah stok dalam koneksi/transaksi yang sudah berjalan. quantity boleh negatif. */
    public long move(Connection c, long outletId, Long warehouseId, long productId, Long variantId,
                     String batchNo, String expiryDate, long quantity, String movementType,
                     String referenceType, Long referenceId, String reason, long performedBy,
                     boolean allowNegative) throws SQLException {
        if (quantity == 0) {
            throw new IllegalArgumentException("Jumlah pergerakan stok tidak boleh nol.");
        }
        String now = DateTimeUtil.isoNow();
        ensureBalance(c, outletId, warehouseId, productId, variantId, batchNo, expiryDate, now);

        StringBuilder update = new StringBuilder("""
                UPDATE stock_balances SET quantity = quantity + ?, updated_at = ?
                WHERE outlet_id = ? AND IFNULL(warehouse_id, 0) = IFNULL(?, 0)
                  AND product_id = ? AND IFNULL(variant_id, 0) = IFNULL(?, 0)
                  AND IFNULL(batch_no, '') = IFNULL(?, '') AND IFNULL(expiry_date, '') = IFNULL(?, '')
                """);
        if (quantity < 0 && !allowNegative) {
            update.append(" AND quantity >= ?");
        }
        int affected;
        try (PreparedStatement ps = c.prepareStatement(update.toString())) {
            int index = 1;
            ps.setLong(index++, quantity);
            ps.setString(index++, now);
            ps.setLong(index++, outletId);
            setNullableLong(ps, index++, warehouseId);
            ps.setLong(index++, productId);
            setNullableLong(ps, index++, variantId);
            ps.setString(index++, batchNo);
            ps.setString(index++, expiryDate);
            if (quantity < 0 && !allowNegative) {
                ps.setLong(index, -quantity);
            }
            affected = ps.executeUpdate();
        }
        if (affected == 0) {
            throw new IllegalStateException("Stok tidak cukup untuk produk ini.");
        }

        long balanceAfter = balance(c, outletId, warehouseId, productId, variantId, batchNo, expiryDate);
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO stock_movements(outlet_id, warehouse_id, product_id, variant_id,
                                            movement_type, quantity, balance_after, reference_type,
                                            reference_id, reason, batch_no, expiry_date,
                                            performed_by, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            int index = 1;
            ps.setLong(index++, outletId);
            setNullableLong(ps, index++, warehouseId);
            ps.setLong(index++, productId);
            setNullableLong(ps, index++, variantId);
            ps.setString(index++, movementType);
            ps.setLong(index++, quantity);
            ps.setLong(index++, balanceAfter);
            ps.setString(index++, referenceType);
            setNullableLong(ps, index++, referenceId);
            ps.setString(index++, reason);
            ps.setString(index++, batchNo);
            ps.setString(index++, expiryDate);
            setNullableLong(ps, index++, performedBy > 0 ? Long.valueOf(performedBy) : null);
            ps.setString(index, now);
            ps.executeUpdate();
        }
        syncCache(c, productId, variantId, balanceAfter, batchNo);
        return balanceAfter;
    }

    public long balance(Connection c, long outletId, Long warehouseId, long productId,
                        Long variantId, String batchNo, String expiryDate) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT quantity FROM stock_balances
                WHERE outlet_id = ? AND IFNULL(warehouse_id, 0) = IFNULL(?, 0)
                  AND product_id = ? AND IFNULL(variant_id, 0) = IFNULL(?, 0)
                  AND IFNULL(batch_no, '') = IFNULL(?, '') AND IFNULL(expiry_date, '') = IFNULL(?, '')
                """)) {
            int index = 1;
            ps.setLong(index++, outletId);
            setNullableLong(ps, index++, warehouseId);
            ps.setLong(index++, productId);
            setNullableLong(ps, index++, variantId);
            ps.setString(index++, batchNo);
            ps.setString(index, expiryDate);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    public long totalBalance(Connection c, long outletId, long productId, Long variantId)
            throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                SELECT COALESCE(SUM(quantity), 0) FROM stock_balances
                WHERE outlet_id = ? AND product_id = ? AND IFNULL(variant_id, 0) = IFNULL(?, 0)
                """)) {
            ps.setLong(1, outletId);
            ps.setLong(2, productId);
            setNullableLong(ps, 3, variantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    /** Saldo untuk laporan: ledger bila ada, kalau belum ada memakai cache stok master. */
    public long totalBalanceWithCache(Connection c, long outletId, long productId, Long variantId)
            throws SQLException {
        String cache = variantId == null
                ? "SELECT stock_quantity FROM products WHERE id = ?"
                : "SELECT stock_quantity FROM product_variants WHERE id = ?";
        String sql = "SELECT COALESCE((SELECT SUM(quantity) FROM stock_balances "
                + "WHERE outlet_id = ? AND product_id = ? AND IFNULL(variant_id, 0) = IFNULL(?, 0)), "
                + "(" + cache + "), 0)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, outletId);
            ps.setLong(2, productId);
            setNullableLong(ps, 3, variantId);
            if (variantId == null) {
                ps.setLong(4, productId);
            } else {
                ps.setLong(4, variantId);
            }
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0L;
            }
        }
    }

    private void ensureBalance(Connection c, long outletId, Long warehouseId, long productId,
                               Long variantId, String batchNo, String expiryDate, String now)
            throws SQLException {
        long initial = 0;
        String source = variantId == null
                ? "SELECT COALESCE(stock_quantity, 0) FROM products WHERE id = ?"
                : "SELECT COALESCE(stock_quantity, 0) FROM product_variants WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(source)) {
            ps.setLong(1, variantId == null ? productId : variantId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    initial = rs.getLong(1);
                }
            }
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO stock_balances(outlet_id, warehouse_id, product_id, variant_id,
                                           batch_no, expiry_date, quantity, updated_at)
                SELECT ?, ?, ?, ?, ?, ?, ?, ?
                WHERE NOT EXISTS (
                    SELECT 1 FROM stock_balances
                    WHERE outlet_id = ? AND IFNULL(warehouse_id, 0) = IFNULL(?, 0)
                      AND product_id = ? AND IFNULL(variant_id, 0) = IFNULL(?, 0)
                      AND IFNULL(batch_no, '') = IFNULL(?, '')
                      AND IFNULL(expiry_date, '') = IFNULL(?, '')
                )
                """)) {
            int index = 1;
            ps.setLong(index++, outletId);
            setNullableLong(ps, index++, warehouseId);
            ps.setLong(index++, productId);
            setNullableLong(ps, index++, variantId);
            ps.setString(index++, batchNo);
            ps.setString(index++, expiryDate);
            ps.setLong(index++, initial);
            ps.setString(index++, now);
            ps.setLong(index++, outletId);
            setNullableLong(ps, index++, warehouseId);
            ps.setLong(index++, productId);
            setNullableLong(ps, index++, variantId);
            ps.setString(index++, batchNo);
            ps.setString(index++, expiryDate);
            ps.executeUpdate();
        }
    }

    private void syncCache(Connection c, long productId, Long variantId, long balanceAfter,
                           String batchNo) throws SQLException {
        if (batchNo != null && !batchNo.isBlank()) {
            return;
        }
        String sql = variantId == null
                ? "UPDATE products SET stock_quantity = ? WHERE id = ?"
                : "UPDATE product_variants SET stock_quantity = ? WHERE id = ?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, balanceAfter);
            ps.setLong(2, variantId == null ? productId : variantId);
            ps.executeUpdate();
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
