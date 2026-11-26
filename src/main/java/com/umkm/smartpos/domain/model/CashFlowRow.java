package com.umkm.smartpos.domain.model;

/** Arus kas harian: uang masuk dari penjualan tunai dan uang keluar refund/pengeluaran. */
public record CashFlowRow(String date, long cashIn, long cashOut, long net) {
}
