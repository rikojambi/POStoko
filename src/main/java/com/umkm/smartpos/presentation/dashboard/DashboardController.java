package com.umkm.smartpos.presentation.dashboard;

import com.umkm.smartpos.domain.model.ChartPoint;
import javafx.beans.binding.Bindings;
import javafx.collections.ObservableList;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;

/** Mengikat DashboardView ke DashboardViewModel. */
public final class DashboardController {

    private final DashboardViewModel viewModel;
    private final DashboardView view;

    public DashboardController(DashboardViewModel viewModel, DashboardView view) {
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        view.filterCombo.valueProperty().bindBidirectional(viewModel.selectedFilterProperty());
        view.customRangeBox.visibleProperty().bind(viewModel.customRangeVisibleProperty());
        view.customRangeBox.managedProperty().bind(viewModel.customRangeVisibleProperty());
        view.startPicker.valueProperty().bindBidirectional(viewModel.customStartProperty());
        view.endPicker.valueProperty().bindBidirectional(viewModel.customEndProperty());
        view.refreshButton.setOnAction(event -> viewModel.refresh());

        view.periodLabel.textProperty().bind(viewModel.periodLabelProperty());
        view.salesValue.textProperty().bind(viewModel.salesTotalProperty());
        view.salesComparison.textProperty().bind(viewModel.comparisonProperty());
        view.transactionValue.textProperty().bind(viewModel.transactionCountProperty());
        view.profitValue.textProperty().bind(viewModel.grossProfitProperty());
        view.cogsValue.textProperty().bind(viewModel.cogsProperty());
        view.averageValue.textProperty().bind(viewModel.averageTransactionProperty());
        view.lowStockValue.textProperty().bind(viewModel.lowStockCountProperty());
        view.productCountValue.textProperty().bind(viewModel.productCountProperty());
        view.stockQuantityValue.textProperty().bind(viewModel.stockQuantityProperty());
        view.stockValueValue.textProperty().bind(viewModel.stockValueProperty());
        view.topProductValue.textProperty().bind(viewModel.topProductProperty());
        view.slowProductValue.textProperty().bind(viewModel.slowProductProperty());

        view.errorLabel.textProperty().bind(viewModel.errorMessageProperty());
        view.errorLabel.visibleProperty().bind(Bindings.isNotEmpty(viewModel.errorMessageProperty()));
        view.errorLabel.managedProperty().bind(view.errorLabel.visibleProperty());

        view.paymentTable.setItems(viewModel.payments());
        view.activityTable.setItems(viewModel.activity());

        bindChart(view.dailyChart, "Penjualan harian", viewModel.dailyPoints());
        bindChart(view.monthlyChart, "Penjualan bulanan", viewModel.monthlyPoints());
    }

    private void bindChart(BarChart<String, Number> chart, String name,
                           ObservableList<ChartPoint> points) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(name);
        chart.getData().add(series);
        updateSeries(series, points);
        points.addListener((javafx.beans.InvalidationListener) obs -> updateSeries(series, points));
    }

    private void updateSeries(XYChart.Series<String, Number> series, ObservableList<ChartPoint> points) {
        series.getData().clear();
        for (ChartPoint point : points) {
            series.getData().add(new XYChart.Data<>(point.label(), point.value()));
        }
    }
}
