package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/** Akses key-value pengaturan aplikasi. */
public final class AppSettingsRepository {

    private final DatabaseManager database;

    public AppSettingsRepository(DatabaseManager database) {
        this.database = database;
    }

    public String get(String key, String defaultValue) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT value FROM app_settings WHERE \"key\" = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getString(1) != null ? rs.getString(1) : defaultValue;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca pengaturan: " + key, e);
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        String value = get(key, String.valueOf(defaultValue));
        return Boolean.parseBoolean(value);
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public void set(String key, String value) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO app_settings("key", value, description, updated_at)
                     VALUES (?, ?, ?, ?)
                     ON CONFLICT("key") DO UPDATE SET value = excluded.value, updated_at = excluded.updated_at
                     """)) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.setString(3, "Diperbarui melalui aplikasi");
            ps.setString(4, DateTimeUtil.isoNow());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyimpan pengaturan: " + key, e);
        }
    }

    /** Menyimpan beberapa kunci dalam satu transaksi agar tidak ada pengaturan setengah terubah. */
    public void setAll(Map<String, String> values) {
        if (values == null || values.isEmpty()) {
            return;
        }
        String now = DateTimeUtil.isoNow();
        String sql = "INSERT INTO app_settings(\"key\", value, description, updated_at) "
                + "VALUES (?, ?, ?, ?) "
                + "ON CONFLICT(\"key\") DO UPDATE SET value = excluded.value, "
                + "updated_at = excluded.updated_at";
        try (Connection c = database.getConnection()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (Map.Entry<String, String> entry : values.entrySet()) {
                    ps.setString(1, entry.getKey());
                    ps.setString(2, entry.getValue());
                    ps.setString(3, "Diperbarui melalui aplikasi");
                    ps.setString(4, now);
                    ps.addBatch();
                }
                ps.executeBatch();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyimpan pengaturan", e);
        }
    }

    public Map<String, String> descriptions() {
        Map<String, String> values = new LinkedHashMap<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT \"key\", COALESCE(description, '') FROM app_settings ORDER BY \"key\"");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                values.put(rs.getString(1), rs.getString(2));
            }
            return values;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca keterangan pengaturan", e);
        }
    }

    public Map<String, String> findAll() {
        Map<String, String> values = new LinkedHashMap<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT \"key\", value FROM app_settings ORDER BY \"key\"");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                values.put(rs.getString(1), rs.getString(2));
            }
            return values;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca seluruh pengaturan", e);
        }
    }
}
