package com.umkm.smartpos.domain.model;

/** Pengajuan retur penjualan. */
public record SaleReturn(
        long id, long saleId, long outletId, String returnNo, Long customerId,
        long processedBy, Long supervisorId, String reason, long refundAmount,
        long restockAmount, String status, Long approvedBy, String approvedAt,
        String createdAt, String updatedAt) {
}
