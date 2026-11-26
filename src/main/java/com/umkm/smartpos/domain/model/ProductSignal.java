package com.umkm.smartpos.domain.model;

/** Sinyal produk untuk rekomendasi: stok saat ini dan penjualan pada periode tertentu. */
public record ProductSignal(
        long productId, String sku, String name, long stock, long minStock,
        long soldQuantity, long revenue) {
}
