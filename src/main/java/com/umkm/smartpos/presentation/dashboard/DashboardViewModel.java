package com.umkm.smartpos.presentation.dashboard;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.business.dashboard.DashboardService;
import com.umkm.smartpos.domain.enums.PeriodFilter;
import com.umkm.smartpos.domain.model.ActivityItem;
import com.umkm.smartpos.domain.model.ChartPoint;
import com.umkm.smartpos.domain.model.DashboardSummary;
import com.umkm.smartpos.domain.model.PaymentSummary;
import com.umkm.smartpos.domain.model.ProductRank;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/** ViewModel dashboard: mengubah hasil query menjadi nilai siap tampil. */
public final class DashboardViewModel {

    private final AppContext context;
    private final DashboardService service;

    private final StringProperty salesTotal = new SimpleStringProperty("Rp 0");
    private final StringProperty transactionCount = new SimpleStringProperty("0");
    private final StringProperty grossProfit = new SimpleStringProperty("Rp 0");
    private final StringProperty cogs = new SimpleStringProperty("Rp 0");
    private final StringProperty averageTransaction = new SimpleStringProperty("Rp 0");
    private final StringProperty lowStockCount = new SimpleStringProperty("0");
    private final StringProperty productCount = new SimpleStringProperty("0");
    private final StringProperty stockQuantity = new SimpleStringProperty("0");
    private final StringProperty stockValue = new SimpleStringProperty("Rp 0");
    private final StringProperty topProduct = new SimpleStringProperty("-");
    private final StringProperty slowProduct = new SimpleStringProperty("-");
    private final StringProperty comparison = new SimpleStringProperty("0%");
    private final StringProperty periodLabel = new SimpleStringProperty(PeriodFilter.HARI_INI.label());
    private final StringProperty errorMessage = new SimpleStringProperty();

    private final ObservableList<ChartPoint> dailyPoints = FXCollections.observableArrayList();
    private final ObservableList<ChartPoint> monthlyPoints = FXCollections.observableArrayList();
    private final ObservableList<PaymentSummary> payments = FXCollections.observableArrayList();
    private final ObservableList<ActivityItem> activity = FXCollections.observableArrayList();

    private final ObjectProperty<PeriodFilter> selectedFilter =
            new SimpleObjectProperty<>(PeriodFilter.HARI_INI);
    private final ObjectProperty<LocalDate> customStart = new SimpleObjectProperty<>(LocalDate.now());
    private final ObjectProperty<LocalDate> customEnd = new SimpleObjectProperty<>(LocalDate.now());
    private final BooleanProperty customRangeVisible = new SimpleBooleanProperty(false);

    public DashboardViewModel(AppContext context) {
        this.context = context;
        this.service = context.dashboards();
        selectedFilter.addListener((obs, old, value) -> {
            customRangeVisible.set(value == PeriodFilter.RENTANG_KHUSUS);
            refresh();
        });
        customStart.addListener((obs, old, value) -> refresh());
        customEnd.addListener((obs, old, value) -> refresh());
        refresh();
    }

    public final void refresh() {
        errorMessage.set("");
        try {
            DashboardSummary summary = service.load(context.session().user(),
                    selectedFilter.get(), customStart.get(), customEnd.get());

            salesTotal.set(MoneyUtil.format(summary.salesTotal()));
            transactionCount.set(String.valueOf(summary.transactionCount()));
            grossProfit.set(MoneyUtil.format(summary.grossProfit()));
            cogs.set(MoneyUtil.format(summary.cogs()));
            averageTransaction.set(MoneyUtil.format(summary.averageTransaction()));
            lowStockCount.set(String.valueOf(summary.lowStockCount()));
            productCount.set(String.valueOf(summary.productCount()));
            stockQuantity.set(String.valueOf(summary.stockQuantity()));
            stockValue.set(MoneyUtil.format(summary.stockValue()));
            periodLabel.set(summary.period().label());
            comparison.set(formatComparison(summary.salesTotal(), summary.previousSalesTotal()));
            topProduct.set(describeRank(summary.topProducts()));
            slowProduct.set(describeRank(summary.slowProducts()));

            dailyPoints.setAll(summary.dailySales());
            monthlyPoints.setAll(summary.monthlySales());
            payments.setAll(summary.payments());
            activity.setAll(summary.recentActivity());
        } catch (RuntimeException e) {
            errorMessage.set(e.getMessage() == null ? "Gagal memuat dashboard." : e.getMessage());
        }
    }

    private String formatComparison(long current, long previous) {
        if (previous == 0) {
            return current == 0 ? "0%" : "Baru";
        }
        double change = ((double) (current - previous) / previous) * 100;
        return String.format(Locale.ROOT, "%+.1f%%", change);
    }

    private String describeRank(List<ProductRank> ranks) {
        if (ranks == null || ranks.isEmpty()) {
            return "Belum ada data";
        }
        ProductRank first = ranks.get(0);
        return first.name() + " · " + first.quantity() + " terjual";
    }

    public StringProperty salesTotalProperty() {
        return salesTotal;
    }

    public StringProperty transactionCountProperty() {
        return transactionCount;
    }

    public StringProperty grossProfitProperty() {
        return grossProfit;
    }

    public StringProperty cogsProperty() {
        return cogs;
    }

    public StringProperty averageTransactionProperty() {
        return averageTransaction;
    }

    public StringProperty lowStockCountProperty() {
        return lowStockCount;
    }

    public StringProperty productCountProperty() {
        return productCount;
    }

    public StringProperty stockQuantityProperty() {
        return stockQuantity;
    }

    public StringProperty stockValueProperty() {
        return stockValue;
    }

    public StringProperty topProductProperty() {
        return topProduct;
    }

    public StringProperty slowProductProperty() {
        return slowProduct;
    }

    public StringProperty comparisonProperty() {
        return comparison;
    }

    public StringProperty periodLabelProperty() {
        return periodLabel;
    }

    public StringProperty errorMessageProperty() {
        return errorMessage;
    }

    public ObservableList<ChartPoint> dailyPoints() {
        return dailyPoints;
    }

    public ObservableList<ChartPoint> monthlyPoints() {
        return monthlyPoints;
    }

    public ObservableList<PaymentSummary> payments() {
        return payments;
    }

    public ObservableList<ActivityItem> activity() {
        return activity;
    }

    public ObjectProperty<PeriodFilter> selectedFilterProperty() {
        return selectedFilter;
    }

    public ObjectProperty<LocalDate> customStartProperty() {
        return customStart;
    }

    public ObjectProperty<LocalDate> customEndProperty() {
        return customEnd;
    }

    public BooleanProperty customRangeVisibleProperty() {
        return customRangeVisible;
    }

    public AppContext context() {
        return context;
    }
}
