package com.umkm.smartpos.domain.model;

/** Baris retur yang diajukan kasir. */
public record SaleReturnItemInput(long saleItemId, long quantity, String condition) {
}
