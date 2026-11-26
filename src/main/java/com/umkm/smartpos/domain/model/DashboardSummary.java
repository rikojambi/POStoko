package com.umkm.smartpos.domain.model;

import java.util.List;

/** Semua angka dashboard berasal dari database, bukan konstanta. */
public record DashboardSummary(
        Period period,
        long salesTotal,
        long previousSalesTotal,
        long transactionCount,
        long previousTransactionCount,
        long grossProfit,
        long cogs,
        long averageTransaction,
        int lowStockCount,
        long productCount,
        long stockQuantity,
        long stockValue,
        List<ProductRank> topProducts,
        List<ProductRank> slowProducts,
        List<PaymentSummary> payments,
        List<ChartPoint> dailySales,
        List<ChartPoint> monthlySales,
        List<ActivityItem> recentActivity) {
}
