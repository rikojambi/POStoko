package com.umkm.smartpos.domain.model;

/** Kategori produk. Null parentId berarti kategori root. */
public record Category(
        long id,
        long outletId,
        Long parentId,
        String code,
        String name,
        String icon,
        int sortOrder,
        boolean active,
        String createdAt,
        String updatedAt) {
}
