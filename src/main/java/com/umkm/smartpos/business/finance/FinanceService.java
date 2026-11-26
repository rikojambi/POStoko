package com.umkm.smartpos.business.finance;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.FinanceRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CashFlowRow;
import com.umkm.smartpos.domain.model.ProfitReport;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Laporan laba rugi dan arus kas; kasir tidak memiliki izin melihat laba. */
public final class FinanceService {

    private final FinanceRepository reports;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public FinanceService(FinanceRepository reports, PermissionService permissions,
                          AuditService audit, long outletId) {
        this.reports = reports;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public ProfitReport profit(AuthenticatedUser user, String fromDate, String toDate) {
        permissions.require(user, PermissionCode.REPORT_PROFIT_VIEW);
        DateRange range = parseRange(fromDate, toDate);
        ProfitReport report = reports.profit(outletId, range.from(), range.to(),
                range.label());
        audit.record(user, "REPORT_PROFIT_VIEWED", "finance", "REPORT", range.label(),
                Map.of("from", range.from(), "to", range.to()));
        return report;
    }

    public List<CashFlowRow> cashFlow(AuthenticatedUser user, String fromDate, String toDate) {
        permissions.requireAny(user, PermissionCode.REPORT_SALES_VIEW,
                PermissionCode.REPORT_PROFIT_VIEW);
        DateRange range = parseRange(fromDate, toDate);
        return reports.cashFlow(outletId, range.from(), range.to());
    }

    private static DateRange parseRange(String fromText, String toText) {
        LocalDate from = parseDate(fromText, "Tanggal awal");
        LocalDate to = parseDate(toText, "Tanggal akhir");
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Tanggal awal tidak boleh setelah tanggal akhir.");
        }
        return new DateRange(from.format(DateTimeFormatter.ISO_LOCAL_DATE),
                to.format(DateTimeFormatter.ISO_LOCAL_DATE),
                from.format(DateTimeUtil.DISPLAY_DATE) + " s/d " + to.format(DateTimeUtil.DISPLAY_DATE));
    }

    private static LocalDate parseDate(String value, String field) {
        String text = ValidationUtil.requireText(value, field, 10);
        try {
            return LocalDate.parse(text, DateTimeUtil.DISPLAY_DATE);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(field + " harus DD/MM/YYYY.");
        }
    }

    private record DateRange(String from, String to, String label) {
    }
}
