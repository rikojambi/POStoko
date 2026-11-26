package com.umkm.smartpos.domain.model;

import java.util.List;

/** Permintaan transaksi kasir. Semua nominal rupiah bulat; pajak persentase dibulatkan setelah dihitung. */
public record SaleRequest(
        Long customerId,
        Long shiftId,
        List<CartItem> items,
        List<PaymentInput> payments,
        long discountAmount,
        double taxRate,
        long roundingAmount,
        String notes,
        String idempotencyKey) {
}
