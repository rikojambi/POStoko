package com.umkm.smartpos.domain.model;

/** Baris keranjang kasir sebelum transaksi disimpan. */
public record CartItem(
        long productId,
        Long variantId,
        String name,
        String sku,
        Long unitId,
        long unitPrice,
        long quantity,
        long discountAmount,
        long costAmount) {
}
