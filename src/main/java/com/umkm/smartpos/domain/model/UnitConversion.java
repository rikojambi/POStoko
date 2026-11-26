package com.umkm.smartpos.domain.model;

/** Konversi dari satu satuan ke satuan lain: 1 from = factor to. */
public record UnitConversion(long id, long fromUnitId, long toUnitId, double factor, String createdAt) {
}
