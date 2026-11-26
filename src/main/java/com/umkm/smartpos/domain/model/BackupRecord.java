package com.umkm.smartpos.domain.model;

/** Riwayat cadangan database yang benar-benar dibuat aplikasi. */
public record BackupRecord(
        long id, String type, String path, long size, String checksum,
        String status, String message, String startedAt, String finishedAt, long createdBy) {
}
