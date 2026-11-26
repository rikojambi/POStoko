package com.umkm.smartpos.domain.model;

/** Agregat penjualan per jam untuk melihat jam sibuk. */
public record HourlySalesPoint(int hour, long revenue, long transactions) {
}
