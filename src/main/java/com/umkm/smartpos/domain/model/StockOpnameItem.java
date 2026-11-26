package com.umkm.smartpos.domain.model;

/** Baris hitungan fisik: actual - system menghasilkan selisih yang dicatat ke ledger. */
public record StockOpnameItem(
        long id, long opnameId, long productId, Long variantId, long systemQuantity,
        long actualQuantity, long difference, String notes) {
}
