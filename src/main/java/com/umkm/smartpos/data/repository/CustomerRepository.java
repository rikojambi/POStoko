package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Customer;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access pelanggan. */
public final class CustomerRepository {

    private static final String SELECT = """
            SELECT id, outlet_id, code, name, phone, email, address, joined_at,
                   customer_type, classification, is_active, created_at, updated_at
            FROM customers WHERE deleted_at IS NULL
            """;

    private final DatabaseManager database;

    public CustomerRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<Customer> findAll(long outletId) {
        List<Customer> result = new ArrayList<>();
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
            throw new IllegalStateException("Gagal membaca pelanggan", e);
        }
    }

    public Optional<Customer> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " AND id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca pelanggan id=" + id, e);
        }
    }

    public boolean existsCode(long outletId, String code, long excludeId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT 1 FROM customers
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
            throw new IllegalStateException("Gagal memeriksa kode pelanggan", e);
        }
    }

    public long create(Customer customer) {
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO customers(outlet_id, code, name, phone, email, address, joined_at,
                                           customer_type, classification, is_active, created_at, updated_at)
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, customer, now);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key tidak tersedia");
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat pelanggan: " + customer.name(), e);
        }
    }

    public void update(Customer customer) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE customers SET code = ?, name = ?, phone = ?, email = ?, address = ?,
                                          joined_at = ?, customer_type = ?, classification = ?,
                                          is_active = ?, updated_at = ?
                     WHERE id = ? AND deleted_at IS NULL
                     """)) {
            ps.setString(1, customer.code());
            ps.setString(2, customer.name());
            ps.setString(3, customer.phone());
            ps.setString(4, customer.email());
            ps.setString(5, customer.address());
            ps.setString(6, customer.joinedAt());
            ps.setString(7, customer.customerType());
            ps.setString(8, customer.classification());
            ps.setInt(9, customer.active() ? 1 : 0);
            ps.setString(10, DateTimeUtil.isoNow());
            ps.setLong(11, customer.id());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memperbarui pelanggan id=" + customer.id(), e);
        }
    }

    public void archive(long id) {
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE customers SET code = substr(code, 1, 20) || '-' || ? || '-ARSIP',
                                          deleted_at = ?, is_active = 0, updated_at = ?
                     WHERE id = ? AND deleted_at IS NULL
                     """)) {
            ps.setLong(1, id);
            ps.setString(2, now);
            ps.setString(3, now);
            ps.setLong(4, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengarsipkan pelanggan id=" + id, e);
        }
    }

    private void bind(PreparedStatement ps, Customer c, String now) throws SQLException {
        ps.setLong(1, c.outletId());
        ps.setString(2, c.code());
        ps.setString(3, c.name());
        ps.setString(4, c.phone());
        ps.setString(5, c.email());
        ps.setString(6, c.address());
        ps.setString(7, c.joinedAt());
        ps.setString(8, c.customerType());
        ps.setString(9, c.classification());
        ps.setInt(10, c.active() ? 1 : 0);
        ps.setString(11, now);
        ps.setString(12, now);
    }

    private Customer map(ResultSet rs) throws SQLException {
        return new Customer(
                rs.getLong("id"),
                rs.getLong("outlet_id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("phone"),
                rs.getString("email"),
                rs.getString("address"),
                rs.getString("joined_at"),
                rs.getString("customer_type"),
                rs.getString("classification"),
                rs.getInt("is_active") == 1,
                rs.getString("created_at"),
                rs.getString("updated_at"));
    }
}
