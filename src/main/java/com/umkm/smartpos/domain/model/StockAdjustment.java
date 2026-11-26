package com.umkm.smartpos.domain.model;

/** Permintaan penyesuaian stok manual. */
public record StockAdjustment(long productId, Long variantId, long quantity, String reason) {
}
