package com.umkm.smartpos.domain.model;

/** Catatan kas masuk/keluar dalam satu sesi. */
public record CashMovementRow(
        long id, long sessionId, long outletId, String type, long amount,
        String referenceType, Long referenceId, String description, Long performedBy,
        String createdAt) {
}
