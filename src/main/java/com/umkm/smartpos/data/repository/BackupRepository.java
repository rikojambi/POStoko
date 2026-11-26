package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.BackupRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Data access riwayat cadangan dan checksum-nya. */
public final class BackupRepository {

    private final DatabaseManager database;

    public BackupRepository(DatabaseManager database) {
        this.database = database;
    }

    public long record(long outletId, String type, String path, long size, String checksum,
                       String status, String message, String startedAt, String finishedAt,
                       Long createdBy) {
        String sql = "INSERT INTO backup_logs(outlet_id, backup_type, file_path, file_size, checksum, "
                + "status, message, started_at, finished_at, created_by) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, outletId);
            ps.setString(2, type);
            ps.setString(3, path);
            ps.setLong(4, size);
            ps.setString(5, checksum);
            ps.setString(6, status);
            ps.setString(7, message);
            ps.setString(8, startedAt);
            ps.setString(9, finishedAt);
            if (createdBy == null) {
                ps.setNull(10, java.sql.Types.INTEGER);
            } else {
                ps.setLong(10, createdBy);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("generated key tidak tersedia");
                }
                return keys.getLong(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencatat riwayat cadangan", e);
        }
    }

    public List<BackupRecord> list(int limit) {
        String sql = "SELECT id, backup_type, file_path, file_size, checksum, status, message, "
                + "started_at, finished_at, COALESCE(created_by, 0) AS created_by "
                + "FROM backup_logs ORDER BY id DESC LIMIT ?";
        List<BackupRecord> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Math.max(1, Math.min(limit, 200)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(new BackupRecord(rs.getLong("id"), rs.getString("backup_type"),
                            rs.getString("file_path"), rs.getLong("file_size"),
                            rs.getString("checksum"), rs.getString("status"),
                            rs.getString("message"), rs.getString("started_at"),
                            rs.getString("finished_at"), rs.getLong("created_by")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca riwayat cadangan", e);
        }
    }

    public Optional<String> latestChecksum(String path) {
        String sql = "SELECT checksum FROM backup_logs WHERE file_path = ? AND status = 'success' "
                + "AND checksum IS NOT NULL ORDER BY id DESC LIMIT 1";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, path);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.ofNullable(rs.getString(1)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca checksum cadangan", e);
        }
    }

    public Optional<BackupRecord> latestSuccess() {
        String sql = "SELECT id, backup_type, file_path, file_size, checksum, status, message, "
                + "started_at, finished_at, COALESCE(created_by, 0) AS created_by "
                + "FROM backup_logs WHERE status = 'success' AND checksum IS NOT NULL "
                + "ORDER BY id DESC LIMIT 1";
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                return Optional.empty();
            }
            return Optional.of(new BackupRecord(rs.getLong("id"), rs.getString("backup_type"),
                    rs.getString("file_path"), rs.getLong("file_size"), rs.getString("checksum"),
                    rs.getString("status"), rs.getString("message"), rs.getString("started_at"),
                    rs.getString("finished_at"), rs.getLong("created_by")));
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca cadangan terbaru", e);
        }
    }

    /** Dipakai saat rekamasi restore saat startup, sebelum sesi pengguna tersedia. */
    public long recordSystemRestore(long outletId, String path, String message,
                                    String startedAt, String finishedAt) {
        return record(outletId, "manual", path, 0L, null, "success", message,
                startedAt, finishedAt, null);
    }
}
