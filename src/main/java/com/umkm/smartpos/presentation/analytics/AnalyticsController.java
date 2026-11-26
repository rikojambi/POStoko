package com.umkm.smartpos.presentation.analytics;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.AnalyticsSnapshot;
import com.umkm.smartpos.domain.model.HourlySalesPoint;
import com.umkm.smartpos.domain.model.SalesTrendPoint;
import com.umkm.smartpos.domain.model.TopProductRow;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Mengikat filter dan grafik analitik ke ViewModel tanpa query di UI. */
public final class AnalyticsController {

    private final AppContext context;
    private final AnalyticsViewModel viewModel;
    private final AnalyticsView view;

    public AnalyticsController(AppContext context, AnalyticsViewModel viewModel, AnalyticsView view) {
        this.context = context;
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        for (Button button : view.refreshButtons) {
            button.setOnAction(event -> recalculate());
        }
        for (Label label : view.statusLabels) {
            label.textProperty().bind(viewModel.statusProperty());
        }
        for (Label label : view.errorLabels) {
            label.textProperty().bind(viewModel.errorProperty());
        }
        view.calculateButton.setOnAction(event -> recalculate());
        view.calculateButton.disableProperty().bind(viewModel.canViewProperty().not());

        view.productTable.setItems(viewModel.topProducts());
        view.recommendationTable.setItems(viewModel.recommendations());
        viewModel.snapshotProperty().addListener((obs, old, value) -> {
            if (value != null) {
                fillTrend(view.dailyChart, value.dailySales());
                fillTrend(view.monthlyChart, value.monthlySales());
                fillProducts(view.productChart, value.topProducts());
                fillHourly(view.hourlyChart, value.hourlySales());
            }
        });
    }

    private void recalculate() {
        viewModel.load(view.fromField.getText(), view.toField.getText());
    }

    private static void fillTrend(LineChart<String, Number> chart,
                                  java.util.List<SalesTrendPoint> points) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Omzet");
        for (SalesTrendPoint point : points) {
            series.getData().add(new XYChart.Data<>(point.period(), point.revenue()));
        }
        chart.getData().setAll(series);
    }

    private static void fillProducts(BarChart<String, Number> chart,
                                     java.util.List<TopProductRow> rows) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Omzet");
        for (TopProductRow row : rows) {
            String label = row.sku() == null || row.sku().isBlank()
                    ? row.name() : row.sku();
            series.getData().add(new XYChart.Data<>(label, row.revenue()));
        }
        chart.getData().setAll(series);
    }

    private static void fillHourly(BarChart<String, Number> chart,
                                   java.util.List<HourlySalesPoint> points) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Omzet");
        for (HourlySalesPoint point : points) {
            series.getData().add(new XYChart.Data<>(
                    String.format("%02d", point.hour()), point.revenue()));
        }
        chart.getData().setAll(series);
    }
}
