package com.umkm.smartpos.domain.enums;

/** Filter periode pada dashboard dan laporan. */
public enum PeriodFilter {
    HARI_INI("Hari ini"),
    KEMARIN("Kemarin"),
    MINGGU_INI("Minggu ini"),
    BULAN_INI("Bulan ini"),
    TAHUN_INI("Tahun ini"),
    RENTANG_KHUSUS("Rentang khusus");

    private final String label;

    PeriodFilter(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
