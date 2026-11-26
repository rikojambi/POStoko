package com.umkm.smartpos.data.repository;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.UnitConversion;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Data access konversi antar satuan. */
public final class UnitConversionRepository {

    private final DatabaseManager database;

    public UnitConversionRepository(DatabaseManager database) {
        this.database = database;
    }

    public List<UnitConversion> findAll() {
        List<UnitConversion> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT id, from_unit_id, to_unit_id, factor, created_at
                     FROM unit_conversions ORDER BY from_unit_id, to_unit_id
                     """);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(new UnitConversion(
                        rs.getLong("id"), rs.getLong("from_unit_id"), rs.getLong("to_unit_id"),
                        rs.getDouble("factor"), rs.getString("created_at")));
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca konversi satuan", e);
        }
    }

    public void upsert(long fromUnitId, long toUnitId, double factor) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO unit_conversions(from_unit_id, to_unit_id, factor, created_at)
                     VALUES (?, ?, ?, ?)
                     ON CONFLICT(from_unit_id, to_unit_id) DO UPDATE SET factor = excluded.factor
                     """)) {
            ps.setLong(1, fromUnitId);
            ps.setLong(2, toUnitId);
            ps.setDouble(3, factor);
            ps.setString(4, DateTimeUtil.isoNow());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menyimpan konversi satuan", e);
        }
    }

    public void delete(long id) {
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM unit_conversions WHERE id = ?")) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghapus konversi satuan id=" + id, e);
        }
    }
}
