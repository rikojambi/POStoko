package com.umkm.smartpos.presentation.analytics;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AnalyticsSnapshot;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.HourlySalesPoint;
import com.umkm.smartpos.domain.model.RecommendationRow;
import com.umkm.smartpos.domain.model.SalesTrendPoint;
import com.umkm.smartpos.domain.model.TopProductRow;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;

/** State layar analitik; seluruh agregat berasal dari service dan database. */
public final class AnalyticsViewModel {

    private final AppContext context;
    private final AuthenticatedUser user;

    private final ObservableList<SalesTrendPoint> daily = FXCollections.observableArrayList();
    private final ObservableList<SalesTrendPoint> monthly = FXCollections.observableArrayList();
    private final ObservableList<TopProductRow> topProducts = FXCollections.observableArrayList();
    private final ObservableList<HourlySalesPoint> hourly = FXCollections.observableArrayList();
    private final ObservableList<RecommendationRow> recommendations = FXCollections.observableArrayList();

    private final ObjectProperty<AnalyticsSnapshot> snapshot = new SimpleObjectProperty<>();
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final BooleanProperty canView = new SimpleBooleanProperty();

    public AnalyticsViewModel(AppContext context) {
        this.context = context;
        this.user = context.session().user();
        canView.set(context.permissions().has(user, PermissionCode.ANALYTICS_VIEW));
        load(defaultFrom(), defaultTo());
    }

    public void load(String fromDate, String toDate) {
        error.set("");
        try {
            AnalyticsSnapshot result = context.analytics().snapshot(user, fromDate, toDate);
            snapshot.set(result);
            daily.setAll(result.dailySales());
            monthly.setAll(result.monthlySales());
            topProducts.setAll(result.topProducts());
            hourly.setAll(result.hourlySales());
            recommendations.setAll(result.recommendations());
            status.set("Analitik " + result.label() + " | " + result.recommendations().size()
                    + " rekomendasi dari data transaksi dan stok");
        } catch (RuntimeException e) {
            String message = e.getMessage();
            error.set(message == null || message.isBlank() ? "Gagal memuat analitik." : message);
            status.set("");
        }
    }

    public ObservableList<SalesTrendPoint> daily() {
        return daily;
    }

    public ObservableList<SalesTrendPoint> monthly() {
        return monthly;
    }

    public ObservableList<TopProductRow> topProducts() {
        return topProducts;
    }

    public ObservableList<HourlySalesPoint> hourly() {
        return hourly;
    }

    public ObservableList<RecommendationRow> recommendations() {
        return recommendations;
    }

    public ObjectProperty<AnalyticsSnapshot> snapshotProperty() {
        return snapshot;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public BooleanProperty canViewProperty() {
        return canView;
    }

    public static String defaultFrom() {
        return LocalDate.now().withDayOfMonth(1)
                .format(com.umkm.smartpos.util.DateTimeUtil.DISPLAY_DATE);
    }

    public static String defaultTo() {
        return LocalDate.now().format(com.umkm.smartpos.util.DateTimeUtil.DISPLAY_DATE);
    }
}
