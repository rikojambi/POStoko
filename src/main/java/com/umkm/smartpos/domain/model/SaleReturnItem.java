package com.umkm.smartpos.domain.model;

/** Baris retur dengan kondisi barang dan jumlah stok yang dikembalikan. */
public record SaleReturnItem(
        long id, long returnId, long saleItemId, long quantity, String condition,
        long refundAmount, long restockedQuantity, String createdAt) {
}
