package com.umkm.smartpos.domain.model;

/** Data pelanggan dan klasifikasinya. */
public record Customer(
        long id,
        long outletId,
        String code,
        String name,
        String phone,
        String email,
        String address,
        String joinedAt,
        String customerType,
        String classification,
        boolean active,
        String createdAt,
        String updatedAt) {
}
