package com.umkm.smartpos.domain.model;

/** Pembayaran transaksi; satu transaksi dapat memiliki beberapa metode. */
public record SalePayment(
        long id,
        long saleId,
        String method,
        long amount,
        String referenceNo,
        String paidAt,
        String createdAt) {
}
