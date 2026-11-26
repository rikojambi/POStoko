package com.umkm.smartpos.domain.model;

/** Kontribusi produk terhadap penjualan dan laba pada suatu periode. */
public record TopProductRow(
        Long productId, String name, String sku, long quantity, long revenue, long profit) {
}
