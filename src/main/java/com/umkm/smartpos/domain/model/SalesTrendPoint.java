package com.umkm.smartpos.domain.model;

/** Titik tren penjualan harian atau bulanan dari transaksi nyata. */
public record SalesTrendPoint(String period, long revenue, long transactions) {
}
