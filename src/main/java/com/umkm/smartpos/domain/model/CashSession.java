package com.umkm.smartpos.domain.model;

/** Sesi kas (shift) dengan saldo awal, saldo akhir, dan selisih kas. */
public record CashSession(
        long id, long outletId, long cashierId, String sessionNo, String openedAt,
        String closedAt, long openingCash, Long expectedCash, Long actualCash,
        Long differenceAmount, String status, String notes, String createdAt) {
}
