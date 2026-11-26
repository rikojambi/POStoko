package com.umkm.smartpos.business.dashboard;

import com.umkm.smartpos.business.auth.AccessDeniedException;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.DashboardRepository;
import com.umkm.smartpos.domain.enums.PeriodFilter;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.DashboardSummary;
import com.umkm.smartpos.domain.model.Period;
import com.umkm.smartpos.domain.enums.PermissionCode;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;

/** Menyusun periode, memeriksa permission, dan memuat ringkasan dashboard. */
public final class DashboardService {

    private final DashboardRepository repository;
    private final PermissionService permissionService;
    private final Clock clock;
    private final long outletId;

    public DashboardService(DashboardRepository repository,
                            PermissionService permissionService,
                            Clock clock,
                            long outletId) {
        this.repository = repository;
        this.permissionService = permissionService;
        this.clock = clock;
        this.outletId = outletId;
    }

    public DashboardSummary load(AuthenticatedUser user, PeriodFilter filter,
                                 LocalDate customStart, LocalDate customEnd) {
        permissionService.require(user, PermissionCode.DASHBOARD_VIEW);
        Period period = buildPeriod(filter, customStart, customEnd);
        return repository.load(outletId, period);
    }

    public Period buildPeriod(PeriodFilter filter, LocalDate customStart, LocalDate customEnd) {
        PeriodFilter activeFilter = filter == null ? PeriodFilter.HARI_INI : filter;
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime start;
        LocalDateTime end;
        String label = activeFilter.label();

        switch (activeFilter) {
            case KEMARIN -> {
                start = today.minusDays(1).atStartOfDay();
                end = today.atStartOfDay();
            }
            case MINGGU_INI -> {
                start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
                end = now;
            }
            case BULAN_INI -> {
                start = today.with(TemporalAdjusters.firstDayOfMonth()).atStartOfDay();
                end = now;
            }
            case TAHUN_INI -> {
                start = today.with(TemporalAdjusters.firstDayOfYear()).atStartOfDay();
                end = now;
            }
            case RENTANG_KHUSUS -> {
                LocalDate from = customStart == null ? today : customStart;
                LocalDate to = customEnd == null ? today : customEnd;
                if (to.isBefore(from)) {
                    LocalDate tmp = from;
                    from = to;
                    to = tmp;
                }
                start = from.atStartOfDay();
                end = to.plusDays(1).atStartOfDay();
                label = from + " s.d. " + to;
            }
            case HARI_INI -> {
                start = today.atStartOfDay();
                end = now;
            }
            default -> throw new AccessDeniedException("Filter periode tidak dikenal: " + activeFilter);
        }

        Duration length = Duration.between(start, end);
        if (length.isNegative() || length.isZero()) {
            end = start.plusMinutes(1);
            length = Duration.ofMinutes(1);
        }
        LocalDateTime previousEnd = start;
        LocalDateTime previousStart = start.minus(length);
        return new Period(filter, start, end, previousStart, previousEnd, label);
    }
}
