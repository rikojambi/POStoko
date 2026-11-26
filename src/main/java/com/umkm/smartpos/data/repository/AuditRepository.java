package com.umkm.smartpos.data.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.domain.model.ActivityItem;
import com.umkm.smartpos.domain.model.AuditLogRow;
import com.umkm.smartpos.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Audit log aktivitas penting. */
public final class AuditRepository {

    private final DatabaseManager database;
    private final ObjectMapper objectMapper;

    public AuditRepository(DatabaseManager database) {
        this.database = database;
        this.objectMapper = new ObjectMapper();
    }

    public void record(Long userId, String username, String action, String module,
                       String entityType, String entityId, Map<String, Object> details) {
        String json = null;
        if (details != null && !details.isEmpty()) {
            try {
                json = objectMapper.writeValueAsString(details);
            } catch (JsonProcessingException e) {
                json = "{\"error\":\"serialization_failed\"}";
            }
        }
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     INSERT INTO audit_logs(user_id, username_snapshot, action, module,
                                            entity_type, entity_id, details_json, created_at)
                     VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                     """)) {
            if (userId == null) {
                ps.setNull(1, java.sql.Types.INTEGER);
            } else {
                ps.setLong(1, userId);
            }
            ps.setString(2, username);
            ps.setString(3, action);
            ps.setString(4, module);
            ps.setString(5, entityType);
            ps.setString(6, entityId);
            ps.setString(7, json);
            ps.setString(8, DateTimeUtil.isoNow());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menulis audit log: " + action, e);
        }
    }

    public List<ActivityItem> findRecent(int limit) {
        List<ActivityItem> items = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT created_at, COALESCE(username_snapshot, 'sistem') AS username, action, module
                     FROM audit_logs ORDER BY created_at DESC, id DESC LIMIT ?
                     """)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    items.add(new ActivityItem(
                            DateTimeUtil.display(DateTimeUtil.parseIso(rs.getString("created_at"))),
                            rs.getString("username"),
                            rs.getString("action"),
                            rs.getString("module")));
                }
            }
            return items;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca audit log terbaru", e);
        }
    }

    public List<AuditLogRow> search(String fromIso, String toIso, String username,
                                    String action, int limit) {
        StringBuilder sql = new StringBuilder("SELECT id, created_at, ")
                .append("COALESCE(username_snapshot, 'sistem') AS username, action, module, ")
                .append("COALESCE(entity_type, '') AS entity_type, ")
                .append("COALESCE(entity_id, '') AS entity_id, ")
                .append("COALESCE(details_json, '') AS details FROM audit_logs WHERE 1 = 1");
        List<String> parameters = new ArrayList<>();
        if (fromIso != null && !fromIso.isBlank()) {
            sql.append(" AND date(created_at) >= ?");
            parameters.add(fromIso);
        }
        if (toIso != null && !toIso.isBlank()) {
            sql.append(" AND date(created_at) <= ?");
            parameters.add(toIso);
        }
        if (username != null && !username.isBlank()) {
            sql.append(" AND LOWER(COALESCE(username_snapshot, 'sistem')) LIKE ?");
            parameters.add("%" + username.toLowerCase() + "%");
        }
        if (action != null && !action.isBlank()) {
            sql.append(" AND LOWER(action) LIKE ?");
            parameters.add("%" + action.toLowerCase() + "%");
        }
        sql.append(" ORDER BY created_at DESC, id DESC LIMIT ?");
        parameters.add(String.valueOf(Math.max(1, Math.min(limit, 500))));

        List<AuditLogRow> result = new ArrayList<>();
        try (Connection c = database.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < parameters.size(); i++) {
                ps.setString(i + 1, parameters.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String created = rs.getString("created_at");
                    String display = created == null ? "-" : DateTimeUtil.display(DateTimeUtil.parseIso(created));
                    result.add(new AuditLogRow(rs.getLong("id"), display,
                            rs.getString("username"), rs.getString("action"),
                            rs.getString("module"), rs.getString("entity_type"),
                            rs.getString("entity_id"), rs.getString("details")));
                }
            }
            return result;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mencari audit log", e);
        }
    }
}
