package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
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

/** Data access produk dan varian. Method ber-Connection dipakai service untuk transaksi atomik. */
public final class ProductRepository {

    private static final String SELECT = """
            SELECT id, outlet_id, sku, barcode, name, category_id, brand, description, unit_id,
                   purchase_price, selling_price, wholesale_price, stock_quantity, min_stock,
                   location, is_active, tax_rate, has_expiry, created_at, updated_at
            FROM products WHERE deleted_at IS NULL
            """;

    private static final String SELECT_VARIANT = """
            SELECT id, product_id, sku, barcode, name, options_json, purchase_price, selling_price,
                   wholesale_price, stock_quantity, min_stock, is_active, created_at, updated_at
            FROM product_variants WHERE deleted_at IS NULL
            """;

    private final DatabaseManager database;

    public ProductRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<Product> findAll(long outletId, String search, boolean includeInactive) {
        StringBuilder sql = new StringBuilder(SELECT).append(" AND outlet_id = ?");
        if (!includeInactive) {
            sql.append(" AND is_active = 1");
        }
        boolean hasSearch = search != null && !search.isBlank();
        if (hasSearch) {
            sql.append("""
                    AND (name LIKE ? OR sku LIKE ? OR COALESCE(barcode, '') LIKE ?
                         OR COALESCE(brand, '') LIKE ?)
                    """);
        }
        sql.append(" ORDER BY name COLLATE NOCASE LIMIT 500");

        List<Product> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            int index = 1;
            ps.setLong(index++, outletId);
            if (hasSearch) {
                String like = "%" + search.trim() + "%";
                ps.setString(index++, like);
                ps.setString(index++, like);
                ps.setString(index++, like);
                ps.setString(index, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca produk", e);
        }
    }

    public Optional<Product> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " AND id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca produk id=" + id, e);
        }
    }

    public Optional<Product> findBySku(long outletId, String sku, long excludeId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT
                     + " AND outlet_id = ? AND sku = ? COLLATE NOCASE AND id <> ? LIMIT 1")) {
            ps.setLong(1, outletId);
            ps.setString(2, sku);
            ps.setLong(3, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa SKU produk", e);
        }
    }

    public Optional<Product> findByBarcode(long outletId, String barcode, long excludeId) {
        if (barcode == null || barcode.isBlank()) {
            return Optional.empty();
        }
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT
                     + " AND outlet_id = ? AND barcode = ? AND id <> ? LIMIT 1")) {
            ps.setLong(1, outletId);
            ps.setString(2, barcode);
            ps.setLong(3, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa barcode produk", e);
        }
    }

    public long countActive(long outletId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT COUNT(*) FROM products
                     WHERE outlet_id = ? AND is_active = 1 AND deleted_at IS NULL
                     """)) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung produk", e);
        }
    }

    public long countByCategory(long categoryId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT COUNT(*) FROM products
                     WHERE category_id = ? AND deleted_at IS NULL
                     """)) {
            ps.setLong(1, categoryId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung produk pada kategori", e);
        }
    }

    public long stockValue(long outletId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT COALESCE(SUM(stock_quantity * selling_price), 0)
                     FROM products WHERE outlet_id = ? AND is_active = 1 AND deleted_at IS NULL
                     """)) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung nilai stok", e);
        }
    }

    public long create(Connection c, Product product, long actorId) throws SQLException {
        String now = DateTimeUtil.isoNow();
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO products(outlet_id, sku, barcode, name, category_id, brand, description,
                                     unit_id, purchase_price, selling_price, wholesale_price,
                                     stock_quantity, min_stock, location, is_active, tax_rate,
                                     has_expiry, created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, Statement.RETURN_GENERATED_KEYS)) {
            bindProductCreate(ps, product, actorId, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key tidak tersedia");
                }
                return keys.getLong(1);
            }
        }
    }

    public void update(Connection c, Product product, long actorId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE products SET sku = ?, barcode = ?, name = ?, category_id = ?, brand = ?,
                                    description = ?, unit_id = ?, purchase_price = ?, selling_price = ?,
                                    wholesale_price = ?, stock_quantity = ?, min_stock = ?, location = ?,
                                    is_active = ?, tax_rate = ?, has_expiry = ?, updated_at = ?, updated_by = ?
                WHERE id = ? AND deleted_at IS NULL
                """)) {
            bindProductUpdate(ps, product, actorId, DateTimeUtil.isoNow());
            ps.executeUpdate();
        }
    }

    public void archive(Connection c, long id, long actorId) throws SQLException {
        String now = DateTimeUtil.isoNow();
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE products SET sku = substr(sku, 1, 40) || '-' || ? || '-ARSIP',
                                    deleted_at = ?, is_active = 0, updated_at = ?, updated_by = ?
                WHERE id = ? AND deleted_at IS NULL
                """)) {
            ps.setLong(1, id);
            ps.setString(2, now);
            ps.setString(3, now);
            ps.setLong(4, actorId);
            ps.setLong(5, id);
            ps.executeUpdate();
        }
    }

    public List<ProductVariant> findVariants(long productId) {
        return findVariants(productId, false);
    }

    public List<ProductVariant> findVariants(long productId, boolean includeInactive) {
        String sql = SELECT_VARIANT + " AND product_id = ?";
        if (!includeInactive) {
            sql += " AND is_active = 1";
        }
        sql += " ORDER BY name COLLATE NOCASE";
        List<ProductVariant> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapVariant(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca varian produk id=" + productId, e);
        }
    }

    public void upsertVariant(Connection c, ProductVariant variant) throws SQLException {
        String now = DateTimeUtil.isoNow();
        if (variant.id() > 0) {
            try (PreparedStatement ps = c.prepareStatement("""
                    UPDATE product_variants SET sku = ?, barcode = ?, name = ?, options_json = ?,
                                               purchase_price = ?, selling_price = ?, wholesale_price = ?,
                                               stock_quantity = ?, min_stock = ?, is_active = ?, updated_at = ?
                    WHERE id = ? AND deleted_at IS NULL
                    """)) {
                bindVariant(ps, variant, now, 1);
                ps.setLong(12, variant.id());
                ps.executeUpdate();
            }
            return;
        }
        try (PreparedStatement ps = c.prepareStatement("""
                INSERT INTO product_variants(product_id, sku, barcode, name, options_json,
                                             purchase_price, selling_price, wholesale_price,
                                             stock_quantity, min_stock, is_active, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            ps.setLong(1, variant.productId());
            bindVariant(ps, variant, now, 2);
            ps.setString(12, now);
            ps.setString(13, now);
            ps.executeUpdate();
        }
    }

    public void archiveVariants(Connection c, List<Long> ids) throws SQLException {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        String placeholders = String.join(",", ids.stream().map(id -> "?").toList());
        String now = DateTimeUtil.isoNow();
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE product_variants SET deleted_at = ?, is_active = 0, updated_at = ?
                WHERE id IN (""" + placeholders + ")")) {
            ps.setString(1, now);
            ps.setString(2, now);
            for (int i = 0; i < ids.size(); i++) {
                ps.setLong(i + 3, ids.get(i));
            }
            ps.executeUpdate();
        }
    }

    public void archiveVariantsOf(Connection c, long productId) throws SQLException {
        String now = DateTimeUtil.isoNow();
        try (PreparedStatement ps = c.prepareStatement("""
                UPDATE product_variants SET deleted_at = ?, is_active = 0, updated_at = ?
                WHERE product_id = ? AND deleted_at IS NULL
                """)) {
            ps.setString(1, now);
            ps.setString(2, now);
            ps.setLong(3, productId);
            ps.executeUpdate();
        }
    }

    private void bindProductCreate(PreparedStatement ps, Product p, long actorId, String now)
            throws SQLException {
        ps.setLong(1, p.outletId());
        ps.setString(2, p.sku());
        ps.setString(3, p.barcode());
        ps.setString(4, p.name());
        setNullableLong(ps, 5, p.categoryId());
        ps.setString(6, p.brand());
        ps.setString(7, p.description());
        ps.setLong(8, p.unitId());
        ps.setLong(9, p.purchasePrice());
        ps.setLong(10, p.sellingPrice());
        ps.setLong(11, p.wholesalePrice());
        ps.setLong(12, p.stockQuantity());
        ps.setLong(13, p.minStock());
        ps.setString(14, p.location());
        ps.setInt(15, p.active() ? 1 : 0);
        ps.setDouble(16, p.taxRate());
        ps.setInt(17, p.hasExpiry() ? 1 : 0);
        ps.setString(18, now);
        ps.setString(19, now);
        ps.setLong(20, actorId);
        ps.setLong(21, actorId);
    }

    private void bindProductUpdate(PreparedStatement ps, Product p, long actorId, String now)
            throws SQLException {
        ps.setString(1, p.sku());
        ps.setString(2, p.barcode());
        ps.setString(3, p.name());
        setNullableLong(ps, 4, p.categoryId());
        ps.setString(5, p.brand());
        ps.setString(6, p.description());
        ps.setLong(7, p.unitId());
        ps.setLong(8, p.purchasePrice());
        ps.setLong(9, p.sellingPrice());
        ps.setLong(10, p.wholesalePrice());
        ps.setLong(11, p.stockQuantity());
        ps.setLong(12, p.minStock());
        ps.setString(13, p.location());
        ps.setInt(14, p.active() ? 1 : 0);
        ps.setDouble(15, p.taxRate());
        ps.setInt(16, p.hasExpiry() ? 1 : 0);
        ps.setString(17, now);
        ps.setLong(18, actorId);
        ps.setLong(19, p.id());
    }

    private void bindVariant(PreparedStatement ps, ProductVariant v, String now, int start)
            throws SQLException {
        ps.setString(start, v.sku());
        ps.setString(start + 1, v.barcode());
        ps.setString(start + 2, v.name());
        ps.setString(start + 3, v.optionsJson());
        ps.setLong(start + 4, v.purchasePrice());
        ps.setLong(start + 5, v.sellingPrice());
        ps.setLong(start + 6, v.wholesalePrice());
        ps.setLong(start + 7, v.stockQuantity());
        ps.setLong(start + 8, v.minStock());
        ps.setInt(start + 9, v.active() ? 1 : 0);
        ps.setString(start + 10, now);
    }

    private void setNullableLong(PreparedStatement ps, int index, Long value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.INTEGER);
        } else {
            ps.setLong(index, value);
        }
    }

    private Product map(ResultSet rs) throws SQLException {
        return new Product(
                rs.getLong("id"),
                rs.getLong("outlet_id"),
                rs.getString("sku"),
                rs.getString("barcode"),
                rs.getString("name"),
                (Long) rs.getObject("category_id"),
                rs.getString("brand"),
                rs.getString("description"),
                rs.getLong("unit_id"),
                rs.getLong("purchase_price"),
                rs.getLong("selling_price"),
                rs.getLong("wholesale_price"),
                rs.getLong("stock_quantity"),
                rs.getLong("min_stock"),
                rs.getString("location"),
                rs.getInt("is_active") == 1,
                rs.getDouble("tax_rate"),
                rs.getInt("has_expiry") == 1,
                rs.getString("created_at"),
                rs.getString("updated_at"));
    }

    private ProductVariant mapVariant(ResultSet rs) throws SQLException {
        return new ProductVariant(
                rs.getLong("id"),
                rs.getLong("product_id"),
                rs.getString("sku"),
                rs.getString("barcode"),
                rs.getString("name"),
                rs.getString("options_json"),
                rs.getLong("purchase_price"),
                rs.getLong("selling_price"),
                rs.getLong("wholesale_price"),
                rs.getLong("stock_quantity"),
                rs.getLong("min_stock"),
                rs.getInt("is_active") == 1,
                rs.getString("created_at"),
                rs.getString("updated_at"));
    }
}
