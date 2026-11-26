package com.umkm.smartpos.domain.model;

/** Baris transaksi dengan snapshot nama/SKU agar riwayat tidak berubah saat master data diubah. */
public record SaleItem(
        long id,
        long saleId,
        Long productId,
        Long variantId,
        String productNameSnapshot,
        String skuSnapshot,
        long quantity,
        Long unitId,
        long unitPrice,
        long discountAmount,
        long taxAmount,
        long subtotal,
        long costAmount,
        String createdAt) {
}
