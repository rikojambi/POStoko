package com.umkm.smartpos.domain.model;

/** Input baris pembelian dari UI. */
public record PurchaseItemInput(long productId, Long variantId, long quantity, long unitCost,
                                long discountAmount, long taxAmount, String batchNo,
                                String expiryDate) {
}
