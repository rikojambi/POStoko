package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Supplier;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access supplier. */
public final class SupplierRepository {

    private static final String SELECT = """
            SELECT id, outlet_id, code, name, address, contact_name, phone, email,
                   payment_term_days, notes, is_active, created_at, updated_at
            FROM suppliers WHERE deleted_at IS NULL
            """;

    private final DatabaseManager database;

    public SupplierRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<Supplier> findAll(long outletId) {
        List<Supplier> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT
                     + " AND outlet_id = ? ORDER BY name COLLATE NOCASE")) {
            ps.setLong(1, outletId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca supplier", e);
        }
    }

    public Optional<Supplier> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " AND id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca supplier id=" + id, e);
        }
    }

    public boolean existsCode(long outletId, String code, long excludeId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT 1 FROM suppliers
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
            throw new IllegalStateException("Gagal memeriksa kode supplier", e);
        }
    }

    public long create(Supplier supplier) {
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO suppliers(outlet_id, code, name, address, contact_name, phone, email,
                                           payment_term_days, notes, is_active, created_at, updated_at)
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, supplier, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key tidak tersedia");
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat supplier: " + supplier.name(), e);
        }
    }

    public void update(Supplier supplier) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE suppliers SET code = ?, name = ?, address = ?, contact_name = ?, phone = ?,
                                          email = ?, payment_term_days = ?, notes = ?, is_active = ?,
                                          updated_at = ?
                     WHERE id = ? AND deleted_at IS NULL
                     """)) {
            ps.setString(1, supplier.code());
            ps.setString(2, supplier.name());
            ps.setString(3, supplier.address());
            ps.setString(4, supplier.contactName());
            ps.setString(5, supplier.phone());
            ps.setString(6, supplier.email());
            ps.setInt(7, supplier.paymentTermDays());
            ps.setString(8, supplier.notes());
            ps.setInt(9, supplier.active() ? 1 : 0);
            ps.setString(10, DateTimeUtil.isoNow());
            ps.setLong(11, supplier.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memperbarui supplier id=" + supplier.id(), e);
        }
    }

    public void archive(long id) {
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE suppliers SET code = substr(code, 1, 20) || '-' || ? || '-ARSIP',
                                          deleted_at = ?, is_active = 0, updated_at = ?
                     WHERE id = ? AND deleted_at IS NULL
                     """)) {
            ps.setLong(1, id);
            ps.setString(2, now);
            ps.setString(3, now);
            ps.setLong(4, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengarsipkan supplier id=" + id, e);
        }
    }

    private void bind(PreparedStatement ps, Supplier s, String now) throws SQLException {
        ps.setLong(1, s.outletId());
        ps.setString(2, s.code());
        ps.setString(3, s.name());
        ps.setString(4, s.address());
        ps.setString(5, s.contactName());
        ps.setString(6, s.phone());
        ps.setString(7, s.email());
        ps.setInt(8, s.paymentTermDays());
        ps.setString(9, s.notes());
        ps.setInt(10, s.active() ? 1 : 0);
        ps.setString(11, now);
        ps.setString(12, now);
    }

    private Supplier map(ResultSet rs) throws SQLException {
        return new Supplier(
                rs.getLong("id"),
                rs.getLong("outlet_id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("address"),
                rs.getString("contact_name"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getInt("payment_term_days"),
                rs.getString("notes"),
                rs.getInt("is_active") == 1,
                rs.getString("created_at"),
                rs.getString("updated_at"));
    }
}
