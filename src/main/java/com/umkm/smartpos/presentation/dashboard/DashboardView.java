package com.umkm.smartpos.presentation.dashboard;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PeriodFilter;
import com.umkm.smartpos.domain.model.ActivityItem;
import com.umkm.smartpos.domain.model.PaymentSummary;
import com.umkm.smartpos.presentation.common.IconFactory;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Tampilan dashboard dengan kartu, grafik, dan tabel ringkas. */
public final class DashboardView {

    private final AppContext context;
    private final DashboardViewModel viewModel;
    private final ScrollPane root = new ScrollPane();

    final ComboBox<PeriodFilter> filterCombo = new ComboBox<>();
    final DatePicker startPicker = new DatePicker();
    final DatePicker endPicker = new DatePicker();
    final HBox customRangeBox = new HBox(8);
    final Button refreshButton = new Button("Muat ulang");
    final Label periodLabel = new Label();
    final Label errorLabel = new Label();

    final Label salesValue = new Label();
    final Label salesComparison = new Label();
    final Label transactionValue = new Label();
    final Label profitValue = new Label();
    final Label cogsValue = new Label();
    final Label averageValue = new Label();
    final Label lowStockValue = new Label();
    final Label productCountValue = new Label();
    final Label stockQuantityValue = new Label();
    final Label stockValueValue = new Label();
    final Label topProductValue = new Label();
    final Label slowProductValue = new Label();

    final BarChart<String, Number> dailyChart = chart("Penjualan 7 hari terakhir");
    final BarChart<String, Number> monthlyChart = chart("Penjualan 12 bulan terakhir");
    final TableView<PaymentSummary> paymentTable = new TableView<>();
    final TableView<ActivityItem> activityTable = new TableView<>();

    public DashboardView(AppContext context) {
        this.context = context;
        this.viewModel = new DashboardViewModel(context);
        build();
        new DashboardController(viewModel, this).bind();
    }

    private void build() {
        root.getStyleClass().add("dashboard-scroll");
        root.setFitToWidth(true);
        root.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        VBox content = new VBox(20);
        content.getStyleClass().add("dashboard-content");
        content.setPadding(new Insets(22, 26, 30, 26));

        content.getChildren().addAll(header(), summaryCards(), detailCards(),
                chartRow(), bottomRow());
        root.setContent(content);
    }

    private Parent header() {
        VBox header = new VBox(10);
        HBox titleRow = new HBox(12);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label title = new Label("Dashboard");
        title.getStyleClass().add("page-title");
        periodLabel.getStyleClass().add("period-label");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        filterCombo.getItems().addAll(PeriodFilter.values());
        filterCombo.getStyleClass().add("appChoiceBox");
        filterCombo.setTooltip(new Tooltip("Pilih periode data"));

        startPicker.setPromptText("Tanggal awal");
        endPicker.setPromptText("Tanggal akhir");
        customRangeBox.getStyleClass().add("custom-range");
        customRangeBox.getChildren().addAll(new Label("Dari"), startPicker,
                new Label("s.d."), endPicker);

        refreshButton.getStyleClass().add("secondaryButton");
        refreshButton.setGraphic(IconFactory.refresh(16));

        titleRow.getChildren().addAll(title, periodLabel, spacer, filterCombo,
                customRangeBox, refreshButton);

        errorLabel.getStyleClass().add("dashboard-error");
        header.getChildren().addAll(titleRow, errorLabel);
        return header;
    }

    private GridPane summaryCards() {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("card-grid");
        grid.setHgap(16);
        grid.setVgap(16);
        configureColumns(grid, 4);

        grid.add(card("Total Penjualan", salesValue, salesComparison, "sales-card"), 0, 0);
        grid.add(card("Transaksi", transactionValue, null, "transaction-card"), 1, 0);
        grid.add(card("Laba Kotor", profitValue, null, "profit-card"), 2, 0);
        grid.add(card("Modal Terjual", cogsValue, null, "cost-card"), 3, 0);
        return grid;
    }

    private GridPane detailCards() {
        GridPane grid = new GridPane();
        grid.getStyleClass().add("card-grid");
        grid.setHgap(16);
        grid.setVgap(16);
        configureColumns(grid, 4);

        grid.add(card("Rata-rata Transaksi", averageValue, null, "average-card"), 0, 0);
        grid.add(card("Stok Hampir Habis", lowStockValue, null, "stock-card"), 1, 0);
        grid.add(card("Jumlah Produk", productCountValue, null, "product-count-card"), 2, 0);
        grid.add(card("Total Stok", stockQuantityValue, null, "stock-qty-card"), 3, 0);
        grid.add(card("Nilai Stok", stockValueValue, null, "stock-value-card"), 0, 1);
        grid.add(card("Produk Terlaris", topProductValue, null, "top-card"), 1, 1);
        grid.add(card("Produk Paling Lambat", slowProductValue, null, "slow-card"), 2, 1);
        grid.add(paymentCard(), 3, 1, 1, 1);
        return grid;
    }

    private void configureColumns(GridPane grid, int columns) {
        for (int i = 0; i < columns; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / columns);
            column.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(column);
        }
    }

    private VBox card(String title, Label value, Label extra, String styleClass) {
        VBox box = new VBox(8);
        box.getStyleClass().addAll("dashboard-card", styleClass);
        box.setPadding(new Insets(16));
        box.setMinHeight(108);

        Label caption = new Label(title);
        caption.getStyleClass().add("card-caption");
        value.getStyleClass().add("card-value");
        value.setWrapText(true);
        box.getChildren().addAll(caption, value);
        if (extra != null) {
            extra.getStyleClass().add("card-extra");
            box.getChildren().add(extra);
        }
        return box;
    }

    private VBox paymentCard() {
        VBox box = new VBox(10);
        box.getStyleClass().addAll("dashboard-card", "payment-card");
        box.setPadding(new Insets(16));
        box.setMinHeight(108);

        Label caption = new Label("Pembayaran Tunai & Non-tunai");
        caption.getStyleClass().add("card-caption");

        TableColumn<PaymentSummary, String> methodCol = new TableColumn<>("Metode");
        methodCol.setCellValueFactory(data ->
                new javafx.beans.property.ReadOnlyStringWrapper(data.getValue().methodLabel()));
        methodCol.setPrefWidth(160);
        TableColumn<PaymentSummary, String> amountCol = new TableColumn<>("Jumlah");
        amountCol.setCellValueFactory(data ->
                new javafx.beans.property.ReadOnlyStringWrapper(MoneyUtil.format(data.getValue().amount())));
        amountCol.setPrefWidth(180);
        paymentTable.getColumns().addAll(methodCol, amountCol);
        paymentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        paymentTable.setPrefHeight(110);
        paymentTable.setPlaceholder(new Label("Belum ada pembayaran pada periode ini"));

        box.getChildren().addAll(caption, paymentTable);
        return box;
    }

    private BarChart<String, Number> chart(String title) {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("");
        yAxis.setTickLabelFormatter(new StringConverter<>() {
            @Override
            public String toString(Number object) {
                return object == null ? "" : MoneyUtil.formatCompact(object.longValue());
            }

            @Override
            public Number fromString(String string) {
                return 0;
            }
        });
        BarChart<String, Number> barChart = new BarChart<>(xAxis, yAxis);
        barChart.setTitle(title);
        barChart.getStyleClass().add("sales-chart");
        barChart.setLegendVisible(false);
        barChart.setAnimated(false);
        barChart.setPrefHeight(250);
        return barChart;
    }

    private HBox chartRow() {
        HBox row = new HBox(16);
        HBox.setHgrow(dailyChart, Priority.ALWAYS);
        HBox.setHgrow(monthlyChart, Priority.ALWAYS);
        dailyChart.setMaxWidth(Double.MAX_VALUE);
        monthlyChart.setMaxWidth(Double.MAX_VALUE);
        row.getChildren().addAll(dailyChart, monthlyChart);
        return row;
    }

    private HBox bottomRow() {
        HBox row = new HBox(16);
        VBox activityBox = new VBox(10);
        activityBox.getStyleClass().addAll("dashboard-card", "activity-card");
        activityBox.setPadding(new Insets(16));
        HBox.setHgrow(activityBox, Priority.ALWAYS);

        TableColumn<ActivityItem, String> timeCol = new TableColumn<>("Waktu");
        timeCol.setCellValueFactory(data ->
                new javafx.beans.property.ReadOnlyStringWrapper(data.getValue().time()));
        TableColumn<ActivityItem, String> userCol = new TableColumn<>("User");
        userCol.setCellValueFactory(data ->
                new javafx.beans.property.ReadOnlyStringWrapper(data.getValue().username()));
        TableColumn<ActivityItem, String> actionCol = new TableColumn<>("Aktivitas");
        actionCol.setCellValueFactory(data ->
                new javafx.beans.property.ReadOnlyStringWrapper(data.getValue().action()));
        activityTable.getColumns().addAll(timeCol, userCol, actionCol);
        activityTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        activityTable.setPrefHeight(180);
        activityTable.setPlaceholder(new Label("Belum ada aktivitas"));

        activityBox.getChildren().addAll(new Label("Aktivitas Terakhir"), activityTable);

        VBox infoBox = new VBox(10);
        infoBox.getStyleClass().addAll("dashboard-card", "info-card");
        infoBox.setPadding(new Insets(16));
        infoBox.setPrefWidth(260);
        Label infoTitle = new Label("Status Sistem");
        infoTitle.getStyleClass().add("card-caption");
        infoBox.getChildren().addAll(infoTitle,
                new Label("Database: lokal (SQLite)"),
                new Label("Outlet aktif: " + context.settings().get("store_name", "Utama")),
                new Label("Modul kasir: tersedia"),
                new Label("Modul laporan: Tahap 5"));
        infoBox.getChildren().stream()
                .filter(node -> node instanceof Label)
                .map(node -> (Label) node)
                .forEach(label -> {
                    if (!label.getStyleClass().contains("card-caption")) {
                        label.getStyleClass().add("info-line");
                    }
                });

        row.getChildren().addAll(activityBox, infoBox);
        return row;
    }

    public Parent root() {
        return root;
    }

    public DashboardViewModel viewModel() {
        return viewModel;
    }
}
