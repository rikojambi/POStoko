package com.umkm.smartpos.domain.model;

import java.util.List;

/** Hasil analitik untuk satu periode; seluruh angka berasal dari database. */
public record AnalyticsSnapshot(
        String label,
        List<SalesTrendPoint> dailySales,
        List<SalesTrendPoint> monthlySales,
        List<TopProductRow> topProducts,
        List<HourlySalesPoint> hourlySales,
        List<RecommendationRow> recommendations) {
}
