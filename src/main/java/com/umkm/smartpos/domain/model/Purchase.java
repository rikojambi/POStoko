package com.umkm.smartpos.domain.model;

/** Pesanan pembelian dari supplier. */
public record Purchase(
        long id, long outletId, long supplierId, String purchaseNo, String orderDate,
        String receivedDate, String status, String paymentStatus, int paymentTermDays,
        long subtotal, long additionalCost, long discountAmount, long taxAmount,
        long totalAmount, long paidAmount, String notes, String createdAt, String updatedAt) {
}
