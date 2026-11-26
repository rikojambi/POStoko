package com.umkm.smartpos.domain.model;

/** Produk utama. Semua harga dan stok disimpan sebagai rupiah bulat/bilangan bulat. */
public record Product(
        long id,
        long outletId,
        String sku,
        String barcode,
        String name,
        Long categoryId,
        String brand,
        String description,
        long unitId,
        long purchasePrice,
        long sellingPrice,
        long wholesalePrice,
        long stockQuantity,
        long minStock,
        String location,
        boolean active,
        double taxRate,
        boolean hasExpiry,
        String createdAt,
        String updatedAt) {
}
