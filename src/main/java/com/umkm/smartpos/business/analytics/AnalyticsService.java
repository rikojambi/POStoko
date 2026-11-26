package com.umkm.smartpos.business.analytics;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AnalyticsRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AnalyticsSnapshot;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.HourlySalesPoint;
import com.umkm.smartpos.domain.model.ProductSignal;
import com.umkm.smartpos.domain.model.RecommendationRow;
import com.umkm.smartpos.domain.model.SalesTrendPoint;
import com.umkm.smartpos.domain.model.TopProductRow;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.MoneyUtil;
import com.umkm.smartpos.util.ValidationUtil;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Analitik penjualan dan rekomendasi stok dengan pembatasan permission. */
public final class AnalyticsService {

    private final AnalyticsRepository repository;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public AnalyticsService(AnalyticsRepository repository, PermissionService permissions,
                            AuditService audit, long outletId) {
        this.repository = repository;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public AnalyticsSnapshot snapshot(AuthenticatedUser user, String fromText, String toText) {
        permissions.require(user, PermissionCode.ANALYTICS_VIEW);
        LocalDate from = parseDate(fromText, "Tanggal awal");
        LocalDate to = parseDate(toText, "Tanggal akhir");
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Tanggal awal tidak boleh setelah tanggal akhir.");
        }
        String fromIso = from.format(DateTimeFormatter.ISO_LOCAL_DATE);
        String toIso = to.format(DateTimeFormatter.ISO_LOCAL_DATE);
        String label = from.format(DateTimeUtil.DISPLAY_DATE) + " s/d "
                + to.format(DateTimeUtil.DISPLAY_DATE);

        List<SalesTrendPoint> daily = repository.dailySales(outletId, fromIso, toIso);
        List<SalesTrendPoint> monthly = repository.monthlySales(outletId, 6);
        List<TopProductRow> top = repository.topProducts(outletId, fromIso, toIso, 10);
        List<HourlySalesPoint> hourly = repository.hourlySales(outletId, fromIso, toIso);
        List<RecommendationRow> recommendations = buildRecommendations(
                repository.productSignals(outletId, fromIso, toIso,
                        AnalyticsRepository.SignalType.LOW_STOCK),
                repository.productSignals(outletId, fromIso, toIso,
                        AnalyticsRepository.SignalType.SLOW_MOVING),
                hourly);
        audit.record(user, "ANALYTICS_VIEWED", "analytics", "REPORT", label,
                Map.of("from", fromIso, "to", toIso, "recommendations", recommendations.size()));
        return new AnalyticsSnapshot(label, daily, monthly, top, hourly, recommendations);
    }

    private static List<RecommendationRow> buildRecommendations(List<ProductSignal> lowStock,
                                                                 List<ProductSignal> slow,
                                                                 List<HourlySalesPoint> hourly) {
        List<RecommendationRow> result = new ArrayList<>();
        for (ProductSignal signal : lowStock) {
            result.add(new RecommendationRow("stok", "Restok " + signal.name(),
                    "Stok " + signal.stock() + " / minimum " + signal.minStock()
                            + "; terjual " + signal.soldQuantity() + " pada periode ini.",
                    Math.max(1, signal.soldQuantity())));
        }
        for (ProductSignal signal : slow) {
            result.add(new RecommendationRow("promosi", "Evaluasi " + signal.name(),
                    "Tidak ada penjualan pada periode ini; stok tersedia " + signal.stock() + ".",
                    signal.stock()));
        }
        hourly.stream().max(Comparator.comparingLong(HourlySalesPoint::transactions))
                .ifPresent(peak -> result.add(new RecommendationRow("operasional",
                        "Siapkan kasir ekstra pukul " + String.format("%02d:00", peak.hour()),
                        peak.transactions() + " transaksi dengan omzet "
                                + MoneyUtil.format(peak.revenue()) + " pada jam tersebut.",
                        peak.transactions())));
        result.sort(Comparator.comparingLong(RecommendationRow::priorityScore).reversed());
        List<RecommendationRow> limited = new ArrayList<>();
        for (RecommendationRow row : result) {
            if (limited.size() >= 20) {
                break;
            }
            limited.add(row);
        }
        return limited;
    }

    private static LocalDate parseDate(String value, String field) {
        String text = ValidationUtil.requireText(value, field, 10);
        try {
            return LocalDate.parse(text, DateTimeUtil.DISPLAY_DATE);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException(field + " harus DD/MM/YYYY.");
        }
    }
}
