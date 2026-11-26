package com.umkm.smartpos.domain.model;

/** Hitungan fisik stok. */
public record StockOpname(
        long id, long outletId, Long warehouseId, String opnameNo, String opnameDate,
        String status, String notes, String createdAt, String updatedAt) {
}
