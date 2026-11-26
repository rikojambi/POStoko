package com.umkm.smartpos.domain.model;

/** Rekap satu sesi kas: penjualan tunai, non-tunai, refund, pengeluaran, dan selisih. */
public record ShiftSummary(
        CashSession session, long cashSales, long nonCashSales, long refunds,
        long expenses, long expectedCash, long difference) {
}
