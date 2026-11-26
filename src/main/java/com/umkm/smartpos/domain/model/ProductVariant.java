package com.umkm.smartpos.domain.model;

/** Varian produk, misalnya ukuran atau rasa. Stok varian dikelola terpisah dari produk induk. */
public record ProductVariant(
        long id,
        long productId,
        String sku,
        String barcode,
        String name,
        String optionsJson,
        long purchasePrice,
        long sellingPrice,
        long wholesalePrice,
        long stockQuantity,
        long minStock,
        boolean active,
        String createdAt,
        String updatedAt) {
}
