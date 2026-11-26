package com.umkm.smartpos.domain.model;

/** Ringkasan stok per produk/varian untuk laporan persediaan. */
public record StockBalanceRow(
        long productId, Long variantId, String productName, String sku, String unitCode,
        long quantity, long minStock, long purchasePrice, long sellingPrice) {
}
