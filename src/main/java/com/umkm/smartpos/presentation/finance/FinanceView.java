package com.umkm.smartpos.presentation.finance;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.CashFlowRow;
import com.umkm.smartpos.domain.model.CashMovementRow;
import com.umkm.smartpos.domain.model.CashSession;
import com.umkm.smartpos.domain.model.Expense;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.TableColumns;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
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

import java.time.LocalDate;
import java.util.List;

/** Modul keuangan: shift kas, pengeluaran, dan laporan laba rugi/arus kas. */
public final class FinanceView {

    private final AppContext context;
    private final FinanceViewModel viewModel;
    private final TabPane root = new TabPane();

    final List<Button> refreshButtons = new java.util.ArrayList<>();
    final List<Label> statusLabels = new java.util.ArrayList<>();
    final List<Label> errorLabels = new java.util.ArrayList<>();

    final TableView<CashSession> sessionTable = new TableView<>();
    final TableView<CashMovementRow> movementTable = new TableView<>();
    final Label summaryLabel = new Label();
    final TextField openingField = new TextField("0");
    final TextField actualField = new TextField("0");
    final TextField shiftNotesField = new TextField();
    final ComboBox<String> movementTypeCombo = new ComboBox<>();
    final TextField movementAmountField = new TextField("0");
    final TextField movementNotesField = new TextField();
    final Button openShiftButton = new Button("Buka shift");
    final Button closeShiftButton = new Button("Tutup shift");
    final Button recordMovementButton = new Button("Catat kas");

    final TableView<Expense> expenseTable = new TableView<>();
    final TextField categoryField = new TextField();
    final TextField expenseDescriptionField = new TextField();
    final TextField expenseAmountField = new TextField("0");
    final TextField expenseDateField = new TextField(LocalDate.now().format(DateTimeUtil.DISPLAY_DATE));
    final ComboBox<String> methodCombo = new ComboBox<>();
    final TextField referenceField = new TextField();
    final CheckBox attachShiftCheck = new CheckBox("Potong kas shift aktif");
    final Button saveExpenseButton = new Button("Simpan pengeluaran");
    final TextField expenseFromField = new TextField();
    final TextField expenseToField = new TextField();
    final Button filterExpenseButton = new Button("Filter tanggal");

    final TextField reportFromField = new TextField(LocalDate.now().withDayOfMonth(1)
            .format(DateTimeUtil.DISPLAY_DATE));
    final TextField reportToField = new TextField(LocalDate.now().format(DateTimeUtil.DISPLAY_DATE));
    final Button calculateButton = new Button("Hitung laporan");
    final Label profitLabel = new Label();
    final TableView<CashFlowRow> cashFlowTable = new TableView<>();

    public FinanceView(AppContext context) {
        this.context = context;
        this.viewModel = new FinanceViewModel(context);
        build();
        new FinanceController(context, viewModel, this).bind();
    }

    private void build() {
        root.getStyleClass().add("master-tabs");
        root.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        root.getTabs().addAll(
                new Tab("Kas & Shift", shiftTab()),
                new Tab("Pengeluaran", expenseTab()),
                new Tab("Laporan", reportTab()));
    }

    private Node shiftTab() {
        sessionTable.getColumns().addAll(
                TableColumns.column("No sesi", CashSession::sessionNo),
                TableColumns.column("Dibuka", CashSession::openedAt),
                TableColumns.column("Ditutup", CashSession::closedAt),
                TableColumns.column("Awal", session -> MoneyUtil.format(session.openingCash())),
                TableColumns.column("Harus", session -> MoneyUtil.format(session.expectedCash())),
                TableColumns.column("Aktual", session -> MoneyUtil.format(session.actualCash())),
                TableColumns.column("Selisih", session -> MoneyUtil.format(session.differenceAmount())),
                TableColumns.column("Status", CashSession::status));
        movementTable.getColumns().addAll(
                TableColumns.column("Waktu", CashMovementRow::createdAt),
                TableColumns.column("Jenis", CashMovementRow::type),
                TableColumns.column("Nominal", movement -> MoneyUtil.format(movement.amount())),
                TableColumns.column("Keterangan", CashMovementRow::description));
        configureTable(sessionTable, "Belum ada sesi kas.");
        configureTable(movementTable, "Belum ada pergerakan kas.");
        sessionTable.setPrefHeight(170);
        movementTable.setPrefHeight(170);

        summaryLabel.getStyleClass().add("master-status");
        summaryLabel.setWrapText(true);
        movementTypeCombo.getItems().addAll("in", "out");
        movementTypeCombo.getSelectionModel().select("out");
        styleControls(openingField, actualField, shiftNotesField, movementTypeCombo,
                movementAmountField, movementNotesField);

        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Saldo awal (Rp)", openingField);
        Forms.add(form, 1, 0, "Saldo akhir (Rp)", actualField);
        Forms.add(form, 0, 1, "Catatan shift", shiftNotesField);
        Forms.add(form, 0, 2, "Jenis kas", movementTypeCombo);
        Forms.add(form, 1, 2, "Nominal (Rp)", movementAmountField);
        Forms.add(form, 0, 3, "Keterangan kas", movementNotesField);
        HBox buttons = new HBox(8, openShiftButton, closeShiftButton, recordMovementButton);

        VBox left = section("Daftar sesi kas", sessionTable,
                section("Pergerakan kas", movementTable));
        VBox right = section("Rekap sesi", summaryLabel, section("Operasional kas", form, buttons));
        return screen("Kas & Shift", left, right);
    }

    private Node expenseTab() {
        expenseTable.getColumns().addAll(
                TableColumns.column("Tanggal", Expense::expenseDate),
                TableColumns.column("Kategori", Expense::category),
                TableColumns.column("Keterangan", Expense::description),
                TableColumns.column("Nominal", expense -> MoneyUtil.format(expense.amount())),
                TableColumns.column("Metode", Expense::paymentMethod),
                TableColumns.column("Bukti", Expense::referenceNo));
        configureTable(expenseTable, "Belum ada pengeluaran.");
        expenseTable.setPrefHeight(260);

        methodCombo.getItems().addAll("cash", "transfer", "qris", "debit", "credit", "ewallet");
        methodCombo.getSelectionModel().select("cash");
        styleControls(categoryField, expenseDescriptionField, expenseAmountField, expenseDateField,
                methodCombo, referenceField, expenseFromField, expenseToField);

        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Kategori", categoryField);
        Forms.add(form, 1, 0, "Nominal (Rp)", expenseAmountField);
        Forms.add(form, 0, 1, "Keterangan", expenseDescriptionField);
        Forms.add(form, 1, 1, "Tanggal (DD/MM/YYYY)", expenseDateField);
        Forms.add(form, 0, 2, "Metode bayar", methodCombo);
        Forms.add(form, 1, 2, "No bukti", referenceField);
        form.add(attachShiftCheck, 0, 3, 2, 1);
        HBox buttons = new HBox(8, saveExpenseButton, filterExpenseButton);

        GridPane filter = new GridPane();
        filter.getStyleClass().add("master-form-grid");
        filter.setHgap(12);
        Forms.add(filter, 0, 0, "Dari", expenseFromField);
        Forms.add(filter, 1, 0, "Sampai", expenseToField);

        VBox left = section("Daftar pengeluaran", expenseTable);
        VBox right = section("Input pengeluaran", form, buttons, filter);
        return screen("Pengeluaran", left, right);
    }

    private Node reportTab() {
        cashFlowTable.getColumns().addAll(
                TableColumns.column("Tanggal", CashFlowRow::date),
                TableColumns.column("Kas masuk", row -> MoneyUtil.format(row.cashIn())),
                TableColumns.column("Kas keluar", row -> MoneyUtil.format(row.cashOut())),
                TableColumns.column("Bersih", row -> MoneyUtil.format(row.net())));
        configureTable(cashFlowTable, "Belum ada arus kas pada periode ini.");
        cashFlowTable.setPrefHeight(220);

        profitLabel.getStyleClass().add("master-status");
        profitLabel.setWrapText(true);
        styleControls(reportFromField, reportToField);

        GridPane filter = new GridPane();
        filter.getStyleClass().add("master-form-grid");
        filter.setHgap(12);
        Forms.add(filter, 0, 0, "Dari (DD/MM/YYYY)", reportFromField);
        Forms.add(filter, 1, 0, "Sampai (DD/MM/YYYY)", reportToField);
        HBox buttons = new HBox(8, calculateButton);

        VBox left = section("Arus kas harian", cashFlowTable);
        VBox right = section("Laporan laba rugi", filter, buttons,
                section("Ringkasan", profitLabel));
        return screen("Laporan", left, right);
    }

    private BorderPane screen(String title, Node left, Node right) {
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

        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.58);
        VBox.setVgrow(split, Priority.ALWAYS);
        HBox.setHgrow(split, Priority.ALWAYS);
        split.setPadding(new Insets(0, 12, 0, 12));

        Label status = Forms.statusLabel();
        Label error = Forms.errorLabel();
        statusLabels.add(status);
        errorLabels.add(error);
        HBox statusBar = new HBox(14, status, error);
        statusBar.getStyleClass().add("master-status-bar");
        statusBar.setPadding(new Insets(6, 20, 12, 20));
        HBox.setHgrow(status, Priority.ALWAYS);

        pane.setTop(toolbar);
        pane.setCenter(new VBox(split, statusBar));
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

    private void styleControls(Control... controls) {
        for (Control control : controls) {
            control.getStyleClass().add(control instanceof ComboBox ? "appChoiceBox" : "appTextField");
            control.setMaxWidth(Double.MAX_VALUE);
        }
    }

    public Parent root() {
        return root;
    }

    public AppContext context() {
        return context;
    }

    public FinanceViewModel viewModel() {
        return viewModel;
    }
}
