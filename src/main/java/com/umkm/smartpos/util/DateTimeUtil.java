package com.umkm.smartpos.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;

/** Utilitas waktu dengan zona lokal dan formatter konsisten. */
public final class DateTimeUtil {

    public static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    public static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    public static final DateTimeFormatter DISPLAY_DATETIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    public static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("HH:mm");
    public static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMM yyyy", new java.util.Locale("id", "ID"));

    private DateTimeUtil() {
    }

    public static String iso(LocalDateTime value) {
        return value.truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(ISO);
    }

    public static String isoNow() {
        return iso(LocalDateTime.now(ZoneId.systemDefault()));
    }

    public static LocalDateTime parseIso(String value) {
        return value == null ? null : LocalDateTime.parse(value, ISO);
    }

    public static String display(LocalDateTime value) {
        return value == null ? "-" : value.format(DISPLAY_DATETIME);
    }

    public static String display(LocalDate value) {
        return value == null ? "-" : value.format(DISPLAY_DATE);
    }

    public static LocalDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay();
    }

    public static LocalDateTime endOfDay(LocalDate date) {
        return date.atTime(23, 59, 59);
    }

    public static LocalDate startOfWeek(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
    }
}
