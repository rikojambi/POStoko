package com.umkm.smartpos.domain.model;

/** Rekomendasi otomatis berdasarkan data penjualan dan stok, bukan data contoh. */
public record RecommendationRow(String type, String title, String detail, long priorityScore) {
}
