package com.umkm.smartpos.domain.model;

/** Baris log audit dengan detail untuk penelusuran administratif. */
public record AuditLogRow(
        long id, String time, String username, String action, String module,
        String entityType, String entityId, String details) {
}
