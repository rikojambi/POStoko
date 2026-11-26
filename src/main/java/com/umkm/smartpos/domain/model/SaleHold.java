package com.umkm.smartpos.domain.model;

/** Keranjang yang ditunda (hold) agar bisa dilanjutkan kemudian. */
public record SaleHold(
        long id,
        long outletId,
        long cashierId,
        String holdNo,
        String cartJson,
        Long customerId,
        String notes,
        String status,
        String expiresAt,
        String createdAt,
        String updatedAt) {
}
