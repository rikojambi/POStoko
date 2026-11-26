package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.RoleRow;
import com.umkm.smartpos.domain.model.User;
import com.umkm.smartpos.domain.model.UserRow;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Data access untuk users, user_roles, dan permission turunannya. */
public final class UserRepository {

    private static final String SELECT = """
            SELECT id, username, full_name, email, phone, password_hash, is_active,
                   must_change_password, failed_login_attempts, locked_until, last_login_at
            FROM users
            """;

    private final DatabaseManager database;

    public UserRepository(DatabaseManager database) {
        this.database = database;
    }

    public Optional<User> findByUsername(String username) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " WHERE username = ? COLLATE NOCASE")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencari user: " + username, e);
        }
    }

    public Optional<User> findById(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(SELECT + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencari user id=" + id, e);
        }
    }

    public boolean existsAnyUser() {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM users LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa keberadaan user", e);
        }
    }

    public long create(String username, String fullName, String passwordHash, String roleCode) {
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            long userId;
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO users(username, full_name, password_hash, is_active,
                                      must_change_password, failed_login_attempts, created_at, updated_at)
                    VALUES (?, ?, ?, 1, 1, 0, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, username);
                ps.setString(2, fullName);
                ps.setString(3, passwordHash);
                ps.setString(4, now);
                ps.setString(5, now);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("generated key tidak tersedia");
                    }
                    userId = keys.getLong(1);
                }
            }
            try (PreparedStatement ps = c.prepareStatement("""
                    INSERT INTO user_roles(user_id, role_id)
                    SELECT ?, id FROM roles WHERE code = ?
                    """)) {
                ps.setLong(1, userId);
                ps.setString(2, roleCode);
                ps.executeUpdate();
            }
            c.commit();
            return userId;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membuat user: " + username, e);
        }
    }

    public void updatePassword(long userId, String newHash) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE users SET password_hash = ?, must_change_password = 0,
                                      failed_login_attempts = 0, locked_until = NULL, updated_at = ?
                     WHERE id = ?
                     """)) {
            ps.setString(1, newHash);
            ps.setString(2, DateTimeUtil.isoNow());
            ps.setLong(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memperbarui password user id=" + userId, e);
        }
    }

    public void updateAfterLogin(long userId) {
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE users SET last_login_at = ?, failed_login_attempts = 0,
                                      locked_until = NULL, updated_at = ?
                     WHERE id = ?
                     """)) {
            ps.setString(1, now);
            ps.setString(2, now);
            ps.setLong(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memperbarui status login user id=" + userId, e);
        }
    }

    public void recordFailedAttempt(long userId, int attempts, String lockedUntil) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE users SET failed_login_attempts = ?, locked_until = ?, updated_at = ?
                     WHERE id = ?
                     """)) {
            ps.setInt(1, attempts);
            ps.setString(2, lockedUntil);
            ps.setString(3, DateTimeUtil.isoNow());
            ps.setLong(4, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencatat percobaan login gagal", e);
        }
    }

    public Set<String> findRolesByUserId(long userId) {
        Set<String> roles = new HashSet<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT r.code FROM user_roles ur JOIN roles r ON r.id = ur.role_id
                     WHERE ur.user_id = ?
                     """)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    roles.add(rs.getString(1));
                }
            }
            return roles;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca role user id=" + userId, e);
        }
    }

    public Set<String> findPermissionsByUserId(long userId) {
        Set<String> permissions = new HashSet<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT DISTINCT p.code
                     FROM user_roles ur
                     JOIN role_permissions rp ON rp.role_id = ur.role_id
                     JOIN permissions p ON p.id = rp.permission_id
                     WHERE ur.user_id = ?
                     """)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    permissions.add(rs.getString(1));
                }
            }
            return permissions;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca permission user id=" + userId, e);
        }
    }

    public List<UserRow> listAll() {
        String sql = "SELECT u.id, u.username, u.full_name, u.email, u.phone, u.is_active, "
                + "u.must_change_password, u.last_login_at, "
                + "COALESCE(GROUP_CONCAT(r.code, ', '), '') AS roles "
                + "FROM users u "
                + "LEFT JOIN user_roles ur ON ur.user_id = u.id "
                + "LEFT JOIN roles r ON r.id = ur.role_id "
                + "WHERE u.deleted_at IS NULL "
                + "GROUP BY u.id ORDER BY u.id";
        List<UserRow> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new UserRow(rs.getLong("id"), rs.getString("username"),
                        rs.getString("full_name"), rs.getString("email"), rs.getString("phone"),
                        rs.getInt("is_active") == 1, rs.getInt("must_change_password") == 1,
                        rs.getString("roles"), rs.getString("last_login_at")));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar pengguna", e);
        }
    }

    public List<RoleRow> roles() {
        String sql = "SELECT r.code, r.name, r.is_system, "
                + "(SELECT COUNT(*) FROM role_permissions rp WHERE rp.role_id = r.id) AS permission_count "
                + "FROM roles r ORDER BY r.id";
        List<RoleRow> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new RoleRow(rs.getString("code"), rs.getString("name"),
                        rs.getInt("permission_count"), rs.getInt("is_system") == 1));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca daftar role", e);
        }
    }

    public boolean roleExists(String code) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT 1 FROM roles WHERE code = ?")) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal memeriksa role", e);
        }
    }

    public void setActive(long userId, boolean active) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE users SET is_active = ?, updated_at = ? WHERE id = ?")) {
            ps.setInt(1, active ? 1 : 0);
            ps.setString(2, DateTimeUtil.isoNow());
            ps.setLong(3, userId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException("Pengguna tidak ditemukan.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengubah status pengguna id=" + userId, e);
        }
    }

    public void replaceRole(long userId, String roleCode) {
        if (!roleExists(roleCode)) {
            throw new IllegalArgumentException("Role tidak ditemukan: " + roleCode);
        }
        String now = DateTimeUtil.isoNow();
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement del = c.prepareStatement(
                        "DELETE FROM user_roles WHERE user_id = ?")) {
                    del.setLong(1, userId);
                    del.executeUpdate();
                }
                try (PreparedStatement ins = c.prepareStatement("""
                        INSERT INTO user_roles(user_id, role_id) SELECT ?, id FROM roles WHERE code = ?
                        """)) {
                    ins.setLong(1, userId);
                    ins.setString(2, roleCode);
                    ins.executeUpdate();
                }
                try (PreparedStatement touch = c.prepareStatement(
                        "UPDATE users SET updated_at = ? WHERE id = ?")) {
                    touch.setString(1, now);
                    touch.setLong(2, userId);
                    touch.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw new IllegalStateException("Gagal mengganti role pengguna id=" + userId, e);
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengganti role pengguna id=" + userId, e);
        }
    }

    public void resetPassword(long userId, String newHash) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     UPDATE users SET password_hash = ?, must_change_password = 1,
                                      failed_login_attempts = 0, locked_until = NULL, updated_at = ?
                     WHERE id = ?
                     """)) {
            ps.setString(1, newHash);
            ps.setString(2, DateTimeUtil.isoNow());
            ps.setLong(3, userId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalArgumentException("Pengguna tidak ditemukan.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mereset password pengguna id=" + userId, e);
        }
    }

    public int countActiveWithRole(String roleCode) {
        String sql = "SELECT COUNT(DISTINCT u.id) FROM users u "
                + "JOIN user_roles ur ON ur.user_id = u.id "
                + "JOIN roles r ON r.id = ur.role_id "
                + "WHERE r.code = ? AND u.is_active = 1 AND u.deleted_at IS NULL";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, roleCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung pengguna aktif per role", e);
        }
    }

    private User map(ResultSet rs) throws SQLException {
        return new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("password_hash"),
                rs.getInt("is_active") == 1,
                rs.getInt("must_change_password") == 1,
                rs.getInt("failed_login_attempts"),
                rs.getString("locked_until"),
                rs.getString("last_login_at"));
    }
}
