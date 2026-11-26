package com.umkm.smartpos.presentation.analytics;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.RecommendationRow;
import com.umkm.smartpos.domain.model.TopProductRow;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.TableColumns;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;

/** Modul analitik: tren, produk terlaris, jam sibuk, dan rekomendasi berbasis data. */
public final class AnalyticsView {

    private final AppContext context;
    private final AnalyticsViewModel viewModel;
    private final TabPane root = new TabPane();

    final List<Button> refreshButtons = new java.util.ArrayList<>();
    final List<Label> statusLabels = new java.util.ArrayList<>();
    final List<Label> errorLabels = new java.util.ArrayList<>();

    final TextField fromField = new TextField(AnalyticsViewModel.defaultFrom());
    final TextField toField = new TextField(AnalyticsViewModel.defaultTo());
    final Button calculateButton = new Button("Hitung ulang");

    final LineChart<String, Number> dailyChart = lineChart("Omzet harian");
    final LineChart<String, Number> monthlyChart = lineChart("Omzet 6 bulan terakhir");
    final BarChart<String, Number> productChart = barChart("10 produk terlaris");
    final TableView<TopProductRow> productTable = new TableView<>();
    final BarChart<String, Number> hourlyChart = barChart("Penjualan per jam");
    final TableView<RecommendationRow> recommendationTable = new TableView<>();

    public AnalyticsView(AppContext context) {
        this.context = context;
        this.viewModel = new AnalyticsViewModel(context);
        build();
        new AnalyticsController(context, viewModel, this).bind();
    }

    private void build() {
        root.getStyleClass().add("master-tabs");
        root.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        root.getTabs().addAll(
                new Tab("Tren Penjualan", trendTab()),
                new Tab("Produk Terlaris", productTab()),
                new Tab("Jam Sibuk & Rekomendasi", recommendationTab()));
    }

    private Node trendTab() {
        configureChart(dailyChart);
        configureChart(monthlyChart);
        configureTable(productTable, "Belum ada data penjualan.");
        dailyChart.setPrefHeight(260);
        monthlyChart.setPrefHeight(260);
        SplitPane split = new SplitPane(dailyChart, monthlyChart);
        split.setDividerPositions(0.5);
        VBox.setVgrow(split, Priority.ALWAYS);
        return screen("Tren Penjualan", split);
    }

    private Node productTab() {
        configureChart(productChart);
        productTable.getColumns().addAll(
                TableColumns.column("Produk", TopProductRow::name),
                TableColumns.column("SKU", TopProductRow::sku),
                TableColumns.column("Terjual", TopProductRow::quantity),
                TableColumns.column("Omzet", row -> MoneyUtil.format(row.revenue())),
                TableColumns.column("Laba", row -> MoneyUtil.format(row.profit())));
        configureTable(productTable, "Belum ada produk terjual pada periode ini.");
        productChart.setPrefHeight(260);
        productTable.setPrefHeight(180);
        VBox left = section("Grafik omzet produk", productChart);
        VBox right = section("Detail produk", productTable);
        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.52);
        VBox.setVgrow(split, Priority.ALWAYS);
        return screen("Produk Terlaris", split);
    }

    private Node recommendationTab() {
        configureChart(hourlyChart);
        recommendationTable.getColumns().addAll(
                TableColumns.column("Jenis", RecommendationRow::type),
                TableColumns.column("Rekomendasi", RecommendationRow::title),
                TableColumns.column("Penjelasan", RecommendationRow::detail),
                TableColumns.column("Skor", RecommendationRow::priorityScore));
        configureTable(recommendationTable, "Belum ada rekomendasi dari data saat ini.");
        hourlyChart.setPrefHeight(260);
        recommendationTable.setPrefHeight(220);
        VBox left = section("Penjualan per jam", hourlyChart);
        VBox right = section("Rekomendasi otomatis", recommendationTable);
        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.5);
        VBox.setVgrow(split, Priority.ALWAYS);
        return screen("Jam Sibuk & Rekomendasi", split);
    }

    private BorderPane screen(String title, Node content) {
        BorderPane pane = new BorderPane();
        Label heading = new Label(title);
        heading.getStyleClass().add("page-title");
        Button refresh = new Button("Muat ulang");
        refresh.getStyleClass().add("secondaryButton");
        refreshButtons.add(refresh);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(10, heading, spacer, refresh);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(16, 18, 10, 18));
        toolbar.getStyleClass().add("master-toolbar");

        GridPane filter = new GridPane();
        filter.getStyleClass().add("master-form-grid");
        filter.setHgap(12);
        filter.setPadding(new Insets(6, 18, 6, 18));
        Forms.add(filter, 0, 0, "Dari (DD/MM/YYYY)", fromField);
        Forms.add(filter, 1, 0, "Sampai (DD/MM/YYYY)", toField);
        filter.add(calculateButton, 2, 0);
        fromField.getStyleClass().add("appTextField");
        toField.getStyleClass().add("appTextField");
        calculateButton.getStyleClass().add("secondaryButton");

        Label status = Forms.statusLabel();
        Label error = Forms.errorLabel();
        statusLabels.add(status);
        errorLabels.add(error);
        HBox statusBar = new HBox(14, status, error);
        statusBar.getStyleClass().add("master-status-bar");
        statusBar.setPadding(new Insets(6, 20, 12, 20));
        HBox.setHgrow(status, Priority.ALWAYS);

        VBox center = new VBox(filter, content, statusBar);
        VBox.setVgrow(content, Priority.ALWAYS);
        pane.setTop(toolbar);
        pane.setCenter(center);
        return pane;
    }

    private VBox section(String title, Node... children) {
        VBox box = new VBox(8);
        box.getChildren().add(new Label(title));
        box.getChildren().addAll(List.of(children));
        box.getStyleClass().add("master-form");
        box.setPadding(new Insets(10));
        return box;
    }

    private void configureTable(TableView<?> table, String placeholder) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(placeholder));
    }

    private static LineChart<String, Number> lineChart(String title) {
        LineChart<String, Number> chart = new LineChart<>(new CategoryAxis(), moneyAxis());
        chart.setTitle(title);
        return chart;
    }

    private static BarChart<String, Number> barChart(String title) {
        BarChart<String, Number> chart = new BarChart<>(new CategoryAxis(), moneyAxis());
        chart.setTitle(title);
        return chart;
    }

    private static NumberAxis moneyAxis() {
        NumberAxis axis = new NumberAxis();
        axis.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number value) {
                return value == null ? "" : MoneyUtil.formatCompact(value.longValue());
            }

            @Override
            public Number fromString(String text) {
                return null;
            }
        });
        return axis;
    }

    private static void configureChart(XYChart<String, Number> chart) {
        chart.setAnimated(false);
        chart.setLegendVisible(false);
    }

    public Parent root() {
        return root;
    }

    public AppContext context() {
        return context;
    }

    public AnalyticsViewModel viewModel() {
        return viewModel;
    }
}
