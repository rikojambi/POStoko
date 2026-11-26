package com.umkm.smartpos.domain.model;

/** Data supplier/pemasok. */
public record Supplier(
        long id,
        long outletId,
        String code,
        String name,
        String address,
        String contactName,
        String phone,
        String email,
        int paymentTermDays,
        String notes,
        boolean active,
        String createdAt,
        String updatedAt) {
}
