package com.umkm.smartpos.util;

import java.util.Locale;

/** Validasi input dasar dipakai sebelum data masuk ke service layer. */
public final class ValidationUtil {

    private ValidationUtil() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    public static String nullable(String value) {
        String trimmed = clean(value);
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static boolean isValidUsername(String value) {
        return value != null && value.matches("^[a-zA-Z0-9._-]{3,32}$");
    }

    public static boolean isValidPassword(String value) {
        return value != null && value.length() >= 8;
    }

    public static boolean isValidEmail(String value) {
        return value == null || value.isBlank()
                || value.matches("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }

    public static boolean isValidCode(String value) {
        return value != null && value.matches("^[A-Za-z0-9._-]{1,40}$");
    }

    public static boolean isValidSku(String value) {
        return value != null && value.matches("^[A-Za-z0-9._/-]{1,64}$");
    }

    public static boolean isValidPhone(String value) {
        return value == null || value.isBlank()
                || value.matches("^[0-9+()\\s-]{8,20}$");
    }

    public static String normalizeUsername(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    public static String requireText(String value, String field, int maxLength) {
        String trimmed = clean(value);
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(field + " wajib diisi.");
        }
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(field + " maksimal " + maxLength + " karakter.");
        }
        return trimmed;
    }

    public static long requireNonNegative(long value, String field) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " tidak boleh negatif.");
        }
        return value;
    }

    public static int requireNonNegative(int value, String field) {
        if (value < 0) {
            throw new IllegalArgumentException(field + " tidak boleh negatif.");
        }
        return value;
    }

    public static long requirePositive(long value, String field) {
        if (value <= 0) {
            throw new IllegalArgumentException(field + " harus lebih dari nol.");
        }
        return value;
    }

    public static double requireNonNegative(double value, String field) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0) {
            throw new IllegalArgumentException(field + " tidak valid.");
        }
        return value;
    }

    public static long parseLong(String value, String field) {
        String text = clean(value).replace(" ", "");
        if (text.isEmpty()) {
            return 0;
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " harus berupa bilangan bulat.");
        }
    }

    public static int parseInt(String value, String field) {
        long parsed = parseLong(value, field);
        if (parsed < Integer.MIN_VALUE || parsed > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(field + " terlalu besar.");
        }
        return (int) parsed;
    }

    /** Menerima desimal dengan titik maupun koma, misalnya "12,5". */
    public static double parseDouble(String value, String field) {
        String text = clean(value).replace(',', '.').replace(" ", "");
        if (text.isEmpty()) {
            return 0;
        }
        try {
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(field + " harus berupa angka.");
        }
    }
}
