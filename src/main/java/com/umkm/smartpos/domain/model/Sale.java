package com.umkm.smartpos.domain.model;

/** Transaksi penjualan. Status completed atau voided. */
public record Sale(
        long id,
        long outletId,
        String invoiceNo,
        Long customerId,
        long cashierId,
        Long shiftId,
        long subtotal,
        long discountAmount,
        long taxAmount,
        long roundingAmount,
        long totalAmount,
        long costAmount,
        long profitAmount,
        String status,
        String notes,
        String idempotencyKey,
        String createdAt,
        String updatedAt) {
}
