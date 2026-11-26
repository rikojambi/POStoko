package com.umkm.smartpos.domain.model;

import java.util.List;

/** Data struk siap cetak/preview/PDF. */
public record Receipt(
        String storeName,
        String storeAddress,
        String storePhone,
        String invoiceNo,
        String createdAt,
        String cashierName,
        String customerName,
        List<SaleItem> items,
        long subtotal,
        long discountAmount,
        long taxAmount,
        long roundingAmount,
        long totalAmount,
        List<SalePayment> payments,
        int paperSize) {
}
