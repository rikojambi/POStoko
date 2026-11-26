package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Category;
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

/** Data access kategori produk. Penghapusan dilakukan dengan soft delete. */
public final class CategoryRepository {

    private static final String SELECT = """
            SELECT id, outlet_id, parent_id, code, name, icon, sort_order, is_active, created_at, updated_at
            FROM categories WHERE deleted_at IS NULL
            """;

    private final DatabaseManager database;

    public CategoryRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<Category> findAll(long outletId) {
        List<Category> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT
                     + " AND outlet_id = ? ORDER BY sort_order, name COLLATE NOCASE")) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca kategori", e);
        }
    }

    public List<Category> findActive(long outletId) {
        List<Category> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT
                     + " AND outlet_id = ? AND is_active = 1 ORDER BY sort_order, name COLLATE NOCASE")) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca kategori aktif", e);
        }
    }

    public Optional<Category> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " AND id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca kategori id=" + id, e);
        }
    }

    public boolean existsName(long outletId, String name, long excludeId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT 1 FROM categories
                     WHERE outlet_id = ? AND deleted_at IS NULL AND name = ? COLLATE NOCASE AND id <> ?
                     LIMIT 1
                     """)) {
            ps.setLong(1, outletId);
            ps.setString(2, name);
            ps.setLong(3, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa nama kategori", e);
        }
    }

    public boolean existsCode(long outletId, String code, long excludeId) {
        if (code == null || code.isBlank()) {
            return false;
        }
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT 1 FROM categories
                     WHERE outlet_id = ? AND deleted_at IS NULL AND code = ? COLLATE NOCASE AND id <> ?
                     LIMIT 1
                     """)) {
            ps.setLong(1, outletId);
            ps.setString(2, code);
            ps.setLong(3, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa kode kategori", e);
        }
    }

    public long create(Category category) {
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO categories(outlet_id, parent_id, code, name, icon, sort_order,
                                            is_active, created_at, updated_at)
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, category, now);
            ps.executeUpdate();
            return generatedId(ps);
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat kategori: " + category.name(), e);
        }
    }

    public void update(Category category) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE categories SET parent_id = ?, code = ?, name = ?, icon = ?, sort_order = ?,
                                           is_active = ?, updated_at = ?
                     WHERE id = ? AND deleted_at IS NULL
                     """)) {
            if (category.parentId() == null) {
                ps.setNull(1, Types.INTEGER);
            } else {
                ps.setLong(1, category.parentId());
            }
            ps.setString(2, category.code());
            ps.setString(3, category.name());
            ps.setString(4, category.icon());
            ps.setInt(5, category.sortOrder());
            ps.setInt(6, category.active() ? 1 : 0);
            ps.setString(7, DateTimeUtil.isoNow());
            ps.setLong(8, category.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memperbarui kategori id=" + category.id(), e);
        }
    }

    public void archive(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE categories SET code = CASE WHEN code IS NULL THEN NULL
                                                        ELSE substr(code, 1, 20) || '-' || ? || '-ARSIP' END,
                                           deleted_at = ?, is_active = 0, updated_at = ?
                     WHERE id = ? AND deleted_at IS NULL
                     """)) {
            String now = DateTimeUtil.isoNow();
            ps.setLong(1, id);
            ps.setString(2, now);
            ps.setString(3, now);
            ps.setLong(4, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengarsipkan kategori id=" + id, e);
        }
    }

    private void bind(PreparedStatement ps, Category category, String now) throws SQLException {
        ps.setLong(1, category.outletId());
        if (category.parentId() == null) {
            ps.setNull(2, Types.INTEGER);
        } else {
            ps.setLong(2, category.parentId());
        }
        ps.setString(3, category.code());
        ps.setString(4, category.name());
        ps.setString(5, category.icon());
        ps.setInt(6, category.sortOrder());
        ps.setInt(7, category.active() ? 1 : 0);
        ps.setString(8, now);
        ps.setString(9, now);
    }

    private long generatedId(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (!keys.next()) {
                throw new SQLException("generated key tidak tersedia");
            }
            return keys.getLong(1);
        }
    }

    private Category map(ResultSet rs) throws SQLException {
        return new Category(
                rs.getLong("id"),
                rs.getLong("outlet_id"),
                (Long) rs.getObject("parent_id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("icon"),
                rs.getInt("sort_order"),
                rs.getInt("is_active") == 1,
                rs.getString("created_at"),
                rs.getString("updated_at"));
    }
}
