package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Mencatat setiap percobaan login, sukses maupun gagal. */
public final class LoginHistoryRepository {

    private final DatabaseManager database;

    public LoginHistoryRepository(DatabaseManager database) {
        this.database = database;
    }

    public long recordAttempt(Long userId, String username, boolean success, String failureReason) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO login_history(user_id, username_snapshot, success, failure_reason, login_at)
                     VALUES (?, ?, ?, ?, ?)
                     """, Statement.RETURN_GENERATED_KEYS)) {
            if (userId == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
            } else {
                ps.setLong(1, userId);
            }
            ps.setString(2, username);
            ps.setInt(3, success ? 1 : 0);
            ps.setString(4, failureReason);
            ps.setString(5, DateTimeUtil.isoNow());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getLong(1) : -1L;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencatat riwayat login", e);
        }
    }

    public void recordLogout(long historyId) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE login_history SET logout_at = ? WHERE id = ?")) {
            ps.setString(1, DateTimeUtil.isoNow());
            ps.setLong(2, historyId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencatat logout id=" + historyId, e);
        }
    }
}
