package com.umkm.smartpos.util;

import java.text.NumberFormat;
import java.util.Locale;

/** Format dan konversi nominal rupiah. Nilai internal selalu long (rupiah bulat). */
public final class MoneyUtil {

    private static final NumberFormat IDR = NumberFormat.getIntegerInstance(new Locale("id", "ID"));

    private MoneyUtil() {
    }

    public static String format(long amount) {
        return "Rp " + IDR.format(amount);
    }

    public static String formatCompact(long amount) {
        Locale locale = new Locale("id", "ID");
        if (amount >= 1_000_000_000L) {
            return "Rp " + String.format(locale, "%.1f M", amount / 1_000_000_000.0);
        }
        if (amount >= 1_000_000L) {
            return "Rp " + String.format(locale, "%.1f jt", amount / 1_000_000.0);
        }
        return format(amount);
    }

    /**
     * Mengubah persentase menjadi rupiah. Memakai BigDecimal agar tidak ada kesalahan floating point.
     * Contoh: pct=10, amount=100000 -> 10000.
     */
    public static long percentOf(long amount, double pct) {
        if (amount <= 0 || pct == 0) {
            return 0;
        }
        return java.math.BigDecimal.valueOf(amount)
                .multiply(java.math.BigDecimal.valueOf(pct))
                .divide(java.math.BigDecimal.valueOf(100), 0, java.math.RoundingMode.HALF_UP)
                .longValueExact();
    }

    public static long safeAdd(long a, long b) {
        return Math.addExact(a, b);
    }
}
