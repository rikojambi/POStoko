package com.umkm.smartpos.domain.model;

/** Baris pesanan pembelian; penerimaan bertahap dipantau lewat quantityReceived. */
public record PurchaseItem(
        long id, long purchaseId, long productId, Long variantId, long unitId,
        long quantityOrdered, long quantityReceived, long unitCost, long discountAmount,
        long taxAmount, long subtotal, String batchNo, String expiryDate) {
}
