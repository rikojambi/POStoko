package com.umkm.smartpos.presentation.inventory;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.OpnameItemInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.PurchaseDetail;
import com.umkm.smartpos.domain.model.PurchaseItem;
import com.umkm.smartpos.domain.model.Sale;
import com.umkm.smartpos.domain.model.SaleItem;
import com.umkm.smartpos.domain.model.SaleReturn;
import com.umkm.smartpos.domain.model.StockBalanceRow;
import com.umkm.smartpos.domain.model.StockMovement;
import com.umkm.smartpos.domain.model.StockOpname;
import com.umkm.smartpos.domain.model.StockOpnameItem;
import com.umkm.smartpos.domain.model.Supplier;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.TableColumns;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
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

/** Modul inventori: ledger stok, pembelian, opname, dan retur. */
public final class InventoryView {

    private final AppContext context;
    private final InventoryViewModel viewModel;
    private final TabPane root = new TabPane();

    final java.util.List<Button> refreshButtons = new java.util.ArrayList<>();
    final java.util.List<Label> statusLabels = new java.util.ArrayList<>();
    final java.util.List<Label> errorLabels = new java.util.ArrayList<>();

    final TableView<StockBalanceRow> stockTable = new TableView<>();
    final TableView<StockMovement> movementTable = new TableView<>();
    final ComboBox<Product> stockProductCombo = new ComboBox<>();
    final TextField adjustQuantityField = new TextField();
    final TextField adjustReasonField = new TextField();
    final Button adjustButton = new Button("Sesuaikan stok");
    final Button movementFilterButton = new Button("Filter pergerakan");

    final TableView<PurchaseDetail> purchaseTable = new TableView<>();
    final TableView<PurchaseItem> purchaseItemTable = new TableView<>();
    final ComboBox<Supplier> supplierCombo = new ComboBox<>();
    final ComboBox<Product> purchaseProductCombo = new ComboBox<>();
    final TextField purchaseQtyField = new TextField("1");
    final TextField purchaseCostField = new TextField("0");
    final TextField purchaseDiscountField = new TextField("0");
    final TextField purchaseTaxField = new TextField("0");
    final TextField purchaseNotesField = new TextField();
    final TextField receiveQtyField = new TextField("1");
    final Button createPurchaseButton = new Button("Simpan pesanan");
    final Button receiveButton = new Button("Terima barang");

    final TableView<StockOpname> opnameTable = new TableView<>();
    final TableView<StockOpnameItem> opnameItemTable = new TableView<>();
    final TableView<OpnameItemInput> draftOpnameTable = new TableView<>();
    final ComboBox<Product> opnameProductCombo = new ComboBox<>();
    final TextField opnameActualField = new TextField("0");
    final TextField opnameItemNotesField = new TextField();
    final TextField opnameNotesField = new TextField();
    final Button addDraftButton = new Button("Tambah baris");
    final Button clearDraftButton = new Button("Kosongkan baris");
    final Button saveOpnameButton = new Button("Simpan opname");
    final Button completeOpnameButton = new Button("Selesaikan opname");

    final TableView<SaleReturn> returnTable = new TableView<>();
    final TableView<SaleItem> saleItemTable = new TableView<>();
    final ComboBox<Sale> saleCombo = new ComboBox<>();
    final ComboBox<SaleItem> returnItemCombo = new ComboBox<>();
    final TextField returnQtyField = new TextField("1");
    final TextField returnReasonField = new TextField();
    final ComboBox<String> conditionCombo = new ComboBox<>();
    final Button requestReturnButton = new Button("Ajukan retur");
    final Button approveReturnButton = new Button("Setujui retur");

    public InventoryView(AppContext context) {
        this.context = context;
        this.viewModel = new InventoryViewModel(context);
        build();
        new InventoryController(context, viewModel, this).bind();
    }

    private void build() {
        root.getStyleClass().add("master-tabs");
        root.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        root.getTabs().addAll(
                tab("Stok & Pergerakan", stockTab()),
                tab("Pembelian", purchaseTab()),
                tab("Opname", opnameTab()),
                tab("Retur", returnTab()));
    }

    private Tab tab(String title, Node content) {
        return new Tab(title, content);
    }

    private Node stockTab() {
        stockTable.getColumns().addAll(
                TableColumns.column("Produk", StockBalanceRow::productName),
                TableColumns.column("SKU", StockBalanceRow::sku),
                TableColumns.column("Satuan", StockBalanceRow::unitCode),
                TableColumns.column("Stok", StockBalanceRow::quantity),
                TableColumns.column("Min", StockBalanceRow::minStock),
                TableColumns.column("Beli", row -> MoneyUtil.format(row.purchasePrice())),
                TableColumns.column("Jual", row -> MoneyUtil.format(row.sellingPrice())));
        movementTable.getColumns().addAll(
                TableColumns.column("Waktu", StockMovement::createdAt),
                TableColumns.column("Produk ID", StockMovement::productId),
                TableColumns.column("Jenis", StockMovement::movementType),
                TableColumns.column("Qty", StockMovement::quantity),
                TableColumns.column("Saldo", StockMovement::balanceAfter),
                TableColumns.column("Keterangan", StockMovement::reason));
        configureTable(stockTable, "Belum ada data stok.");
        configureTable(movementTable, "Belum ada pergerakan stok.");
        stockTable.setPrefHeight(160);
        movementTable.setPrefHeight(180);

        stockProductCombo.setItems(viewModel.products());
        stockProductCombo.setConverter(productConverter());
        styleControls(stockProductCombo, adjustQuantityField, adjustReasonField);

        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Produk", stockProductCombo);
        Forms.add(form, 1, 0, "Jumlah (+/-)", adjustQuantityField);
        Forms.add(form, 0, 1, "Alasan", adjustReasonField);
        HBox buttons = new HBox(8, adjustButton, movementFilterButton);

        VBox left = section("Saldo stok", stockTable,
                section("Pergerakan stok", movementTable));
        VBox right = section("Penyesuaian manual", form, buttons);
        return screen("Stok & Pergerakan", left, right);
    }

    private Node purchaseTab() {
        purchaseTable.getColumns().addAll(
                TableColumns.column("No", detail -> detail.purchase().purchaseNo()),
                TableColumns.column("Tanggal", detail -> detail.purchase().orderDate()),
                TableColumns.column("Status", detail -> detail.purchase().status()),
                TableColumns.column("Total", detail -> MoneyUtil.format(detail.purchase().totalAmount())),
                TableColumns.column("Catatan", detail -> detail.purchase().notes()));
        purchaseItemTable.getColumns().addAll(
                TableColumns.column("Produk ID", PurchaseItem::productId),
                TableColumns.column("Pesan", PurchaseItem::quantityOrdered),
                TableColumns.column("Diterima", PurchaseItem::quantityReceived),
                TableColumns.column("Harga", item -> MoneyUtil.format(item.unitCost())),
                TableColumns.column("Subtotal", item -> MoneyUtil.format(item.subtotal())));
        configureTable(purchaseTable, "Belum ada pesanan pembelian.");
        configureTable(purchaseItemTable, "Pilih pesanan untuk melihat barangnya.");
        purchaseTable.setPrefHeight(150);
        purchaseItemTable.setPrefHeight(120);

        supplierCombo.setItems(viewModel.suppliers());
        supplierCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Supplier supplier) {
                return supplier == null ? "" : supplier.name();
            }

            @Override
            public Supplier fromString(String string) {
                return null;
            }
        });
        purchaseProductCombo.setItems(viewModel.products());
        purchaseProductCombo.setConverter(productConverter());
        styleControls(supplierCombo, purchaseProductCombo, purchaseQtyField, purchaseCostField,
                purchaseDiscountField, purchaseTaxField, purchaseNotesField, receiveQtyField);

        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Supplier", supplierCombo);
        Forms.add(form, 1, 0, "Produk", purchaseProductCombo);
        Forms.add(form, 0, 1, "Jumlah", purchaseQtyField);
        Forms.add(form, 1, 1, "Harga beli (Rp)", purchaseCostField);
        Forms.add(form, 0, 2, "Diskon (Rp)", purchaseDiscountField);
        Forms.add(form, 1, 2, "Pajak (Rp)", purchaseTaxField);
        Forms.add(form, 0, 3, "Catatan", purchaseNotesField);
        Forms.add(form, 1, 3, "Jumlah terima", receiveQtyField);
        HBox buttons = new HBox(8, createPurchaseButton, receiveButton);

        VBox left = section("Daftar pembelian", purchaseTable,
                section("Barang pesanan", purchaseItemTable));
        VBox right = section("Pesanan & penerimaan", form, buttons);
        return screen("Pembelian", left, right);
    }

    private Node opnameTab() {
        opnameTable.getColumns().addAll(
                TableColumns.column("No", StockOpname::opnameNo),
                TableColumns.column("Tanggal", StockOpname::opnameDate),
                TableColumns.column("Status", StockOpname::status),
                TableColumns.column("Catatan", StockOpname::notes));
        opnameItemTable.getColumns().addAll(
                TableColumns.column("Produk ID", StockOpnameItem::productId),
                TableColumns.column("Sistem", StockOpnameItem::systemQuantity),
                TableColumns.column("Fisik", StockOpnameItem::actualQuantity),
                TableColumns.column("Selisih", StockOpnameItem::difference));
        draftOpnameTable.getColumns().addAll(
                TableColumns.column("Produk ID", OpnameItemInput::productId),
                TableColumns.column("Fisik", OpnameItemInput::actualQuantity),
                TableColumns.column("Catatan", OpnameItemInput::notes));
        configureTable(opnameTable, "Belum ada opname.");
        configureTable(opnameItemTable, "Pilih opname untuk melihat barisnya.");
        configureTable(draftOpnameTable, "Belum ada baris draft.");
        opnameTable.setPrefHeight(130);
        opnameItemTable.setPrefHeight(120);
        draftOpnameTable.setPrefHeight(120);

        opnameProductCombo.setItems(viewModel.products());
        opnameProductCombo.setConverter(productConverter());
        styleControls(opnameProductCombo, opnameActualField, opnameItemNotesField, opnameNotesField);

        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Produk", opnameProductCombo);
        Forms.add(form, 1, 0, "Jumlah fisik", opnameActualField);
        Forms.add(form, 0, 1, "Catatan baris", opnameItemNotesField);
        Forms.add(form, 1, 1, "Catatan opname", opnameNotesField);
        HBox buttons = new HBox(8, addDraftButton, clearDraftButton, saveOpnameButton,
                completeOpnameButton);

        VBox left = section("Daftar opname", opnameTable,
                section("Baris tersimpan", opnameItemTable));
        VBox right = section("Draft hitungan", draftOpnameTable, form, buttons);
        return screen("Opname", left, right);
    }

    private Node returnTab() {
        returnTable.getColumns().addAll(
                TableColumns.column("No", SaleReturn::returnNo),
                TableColumns.column("Faktur ID", SaleReturn::saleId),
                TableColumns.column("Alasan", SaleReturn::reason),
                TableColumns.column("Refund", retur -> MoneyUtil.format(retur.refundAmount())),
                TableColumns.column("Status", SaleReturn::status));
        saleItemTable.getColumns().addAll(
                TableColumns.column("Produk", SaleItem::productNameSnapshot),
                TableColumns.column("Qty", SaleItem::quantity),
                TableColumns.column("Harga", item -> MoneyUtil.format(item.unitPrice())),
                TableColumns.column("Subtotal", item -> MoneyUtil.format(item.subtotal())));
        configureTable(returnTable, "Belum ada retur.");
        configureTable(saleItemTable, "Pilih transaksi untuk melihat barangnya.");
        returnTable.setPrefHeight(150);
        saleItemTable.setPrefHeight(150);

        saleCombo.setItems(viewModel.sales());
        saleCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Sale sale) {
                return sale == null ? "" : sale.invoiceNo() + " — "
                        + MoneyUtil.format(sale.totalAmount());
            }

            @Override
            public Sale fromString(String string) {
                return null;
            }
        });
        returnItemCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(SaleItem item) {
                return item == null ? "" : item.productNameSnapshot() + " ("
                        + item.quantity() + ")";
            }

            @Override
            public SaleItem fromString(String string) {
                return null;
            }
        });
        conditionCombo.getItems().addAll("good", "damaged", "lost");
        conditionCombo.getSelectionModel().selectFirst();
        styleControls(saleCombo, returnItemCombo, returnQtyField, returnReasonField, conditionCombo);

        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Transaksi", saleCombo);
        Forms.add(form, 1, 0, "Barang", returnItemCombo);
        Forms.add(form, 0, 1, "Jumlah", returnQtyField);
        Forms.add(form, 1, 1, "Kondisi", conditionCombo);
        Forms.add(form, 0, 2, "Alasan", returnReasonField);
        HBox buttons = new HBox(8, requestReturnButton, approveReturnButton);

        VBox left = section("Daftar retur", returnTable,
                section("Barang transaksi", saleItemTable));
        VBox right = section("Pengajuan retur", form, buttons);
        return screen("Retur", left, right);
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

    private void styleControls(javafx.scene.control.Control... controls) {
        for (javafx.scene.control.Control control : controls) {
            control.getStyleClass().add(control instanceof ComboBox ? "appChoiceBox" : "appTextField");
            control.setMaxWidth(Double.MAX_VALUE);
        }
    }

    private StringConverter<Product> productConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(Product product) {
                return product == null ? "" : product.sku() + " — " + product.name();
            }

            @Override
            public Product fromString(String string) {
                return null;
            }
        };
    }

    public Parent root() {
        return root;
    }

    public AppContext context() {
        return context;
    }

    public InventoryViewModel viewModel() {
        return viewModel;
    }
}
