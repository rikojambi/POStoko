package com.umkm.smartpos.domain.model;

/** Pembayaran yang dimasukkan kasir. Nominal dalam rupiah bulat. */
public record PaymentInput(String method, long amount, String referenceNo) {
}
