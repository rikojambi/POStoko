package com.umkm.smartpos.domain.model;

/** Ringkasan laba rugi untuk satu periode. Semua nilai rupiah bulat. */
public record ProfitReport(
        String label, long revenue, long refunds, long cogs, long grossProfit,
        long operatingExpense, long netProfit, long transactionCount) {
}
