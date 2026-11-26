package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.Outlet;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/** Data access profil outlet. */
public final class OutletRepository {

    private final DatabaseManager database;

    public OutletRepository(DatabaseManager database) {
        this.database = database;
    }

    public Optional<Outlet> findById(long id) {
        String sql = "SELECT id, code, name, address, phone, email, is_main FROM outlets WHERE id = ?";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new Outlet(rs.getLong("id"), rs.getString("code"),
                        rs.getString("name"), rs.getString("address"), rs.getString("phone"),
                        rs.getString("email"), rs.getInt("is_main") == 1));
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca outlet id=" + id, e);
        }
    }

    public void updateProfile(long id, String name, String address, String phone, String email) {
        String sql = "UPDATE outlets SET name = ?, address = ?, phone = ?, email = ?, updated_at = ? "
                + "WHERE id = ? AND deleted_at IS NULL";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, address);
            ps.setString(3, phone);
            ps.setString(4, email);
            ps.setString(5, DateTimeUtil.isoNow());
            ps.setLong(6, id);
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException("Outlet tidak ditemukan.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memperbarui profil outlet", e);
        }
    }
}
