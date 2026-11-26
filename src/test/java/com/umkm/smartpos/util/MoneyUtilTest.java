package com.umkm.smartpos.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MoneyUtilTest {

    @Test
    void formatRupiahIndonesia() {
        assertEquals("Rp 1.500.000", MoneyUtil.format(1_500_000));
        assertEquals("Rp 0", MoneyUtil.format(0));
        assertEquals("Rp -25.000", MoneyUtil.format(-25_000));
    }

    @Test
    void persentaseDibulatkanKeRupiah() {
        assertEquals(10_000, MoneyUtil.percentOf(100_000, 10));
        assertEquals(100, MoneyUtil.percentOf(999, 10));
        assertEquals(0, MoneyUtil.percentOf(100_000, 0));
    }

    @Test
    void formatRingkas() {
        assertEquals("Rp 1,5 jt", MoneyUtil.formatCompact(1_500_000));
        assertEquals("Rp 12.500", MoneyUtil.formatCompact(12_500));
    }
}
