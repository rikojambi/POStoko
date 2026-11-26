package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access satuan produk. */
public final class UnitRepository {

    private static final String SELECT = """
            SELECT id, code, name, is_active, created_at FROM units
            """;

    private final DatabaseManager database;

    public UnitRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<Unit> findAll() {
        List<Unit> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " ORDER BY code")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca satuan", e);
        }
    }

    public List<Unit> findActive() {
        List<Unit> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " WHERE is_active = 1 ORDER BY code")) {
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca satuan aktif", e);
        }
    }

    public Optional<Unit> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca satuan id=" + id, e);
        }
    }

    public boolean existsCode(String code, long excludeId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT 1 FROM units WHERE code = ? COLLATE NOCASE AND id <> ? LIMIT 1
                     """)) {
            ps.setString(1, code);
            ps.setLong(2, excludeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa kode satuan", e);
        }
    }

    public boolean hasProducts(long unitId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT 1 FROM products WHERE unit_id = ? AND deleted_at IS NULL LIMIT 1
                     """)) {
            ps.setLong(1, unitId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa penggunaan satuan", e);
        }
    }

    public long create(Unit unit) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO units(code, name, is_active, created_at) VALUES (?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, unit.code());
            ps.setString(2, unit.name());
            ps.setInt(3, unit.active() ? 1 : 0);
            ps.setString(4, DateTimeUtil.isoNow());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key tidak tersedia");
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat satuan: " + unit.code(), e);
        }
    }

    public void update(Unit unit) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE units SET name = ?, is_active = ? WHERE id = ?
                     """)) {
            ps.setString(1, unit.name());
            ps.setInt(2, unit.active() ? 1 : 0);
            ps.setLong(3, unit.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memperbarui satuan id=" + unit.id(), e);
        }
    }

    public void deactivate(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("UPDATE units SET is_active = 0 WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menonaktifkan satuan id=" + id, e);
        }
    }

    private Unit map(ResultSet rs) throws SQLException {
        return new Unit(rs.getLong("id"), rs.getString("code"), rs.getString("name"),
                rs.getInt("is_active") == 1, rs.getString("created_at"));
    }
}
