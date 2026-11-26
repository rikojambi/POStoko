package com.umkm.smartpos.domain.model;

/** Catatan pergerakan stok. Ledger ini menjadi satu-satunya jalan perubahan stok. */
public record StockMovement(
        long id,
        long outletId,
        Long warehouseId,
        long productId,
        Long variantId,
        String movementType,
        long quantity,
        long balanceAfter,
        String referenceType,
        Long referenceId,
        String reason,
        String batchNo,
        String expiryDate,
        Long performedBy,
        String createdAt) {
}
