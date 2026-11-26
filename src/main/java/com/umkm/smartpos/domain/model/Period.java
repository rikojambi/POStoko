package com.umkm.smartpos.domain.model;

import com.umkm.smartpos.domain.enums.PeriodFilter;

import java.time.LocalDateTime;

/** Rentang tanggal aktif dan rentang pembandingnya. */
public record Period(
        PeriodFilter filter,
        LocalDateTime start,
        LocalDateTime end,
        LocalDateTime previousStart,
        LocalDateTime previousEnd,
        String label) {
}
