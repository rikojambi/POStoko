package com.umkm.smartpos.presentation.pos;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PaymentMethod;
import com.umkm.smartpos.domain.model.CartItem;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.TableColumns;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.Arrays;

/** Layar kasir: cari produk, susun keranjang, pembayaran, dan simpan transaksi. */
public final class PosView {

    private final AppContext context;
    private final PosViewModel viewModel;
    private final BorderPane root = new BorderPane();

    final TextField searchField = new TextField();
    final TextField quantityField = new TextField("1");
    final TextField discountField = new TextField("0");
    final TextField roundingField = new TextField("0");
    final TextField paymentAmountField = new TextField();
    final TextField paymentReferenceField = new TextField();
    final TextField notesField = new TextField();
    final ComboBox<ProductVariant> variantCombo = new ComboBox<>();
    final ComboBox<String> paymentMethodCombo = new ComboBox<>();
    final TableView<Product> productTable = new TableView<>();
    final TableView<CartItem> cartTable = new TableView<>();
    final TableView<PaymentInput> paymentTable = new TableView<>();
    final Button refreshButton = new Button("Muat ulang");
    final Button addButton = new Button("Tambah");
    final Button removeButton = new Button("Hapus item");
    final Button clearButton = new Button("Kosongkan");
    final Button addPaymentButton = new Button("Tambah pembayaran");
    final Button payExactButton = new Button("Tunai pas");
    final Button checkoutButton = new Button("Bayar & Simpan (Ctrl+Enter)");
    final Button holdButton = new Button("Tunda (F2)");
    final Button resumeButton = new Button("Lanjutkan");
    final Button historyButton = new Button("Riwayat");
    final Label statusLabel = Forms.statusLabel();
    final Label errorLabel = Forms.errorLabel();
    final Label subtotalLabel = new Label(MoneyUtil.format(0));
    final Label discountLabel = new Label(MoneyUtil.format(0));
    final Label taxLabel = new Label(MoneyUtil.format(0));
    final Label totalLabel = new Label(MoneyUtil.format(0));
    final Label paidLabel = new Label(MoneyUtil.format(0));
    final Label remainingLabel = new Label(MoneyUtil.format(0));

    public PosView(AppContext context) {
        this.context = context;
        this.viewModel = new PosViewModel(context);
        build();
        new PosController(context, viewModel, this).bind();
    }

    private void build() {
        root.getStyleClass().add("master-screen");
        root.setTop(toolbar());
        root.setCenter(center());
        root.setBottom(statusBar());
    }

    private HBox toolbar() {
        Label title = new Label("Kasir");
        title.getStyleClass().add("page-title");
        searchField.setPromptText("Cari nama, SKU, atau barcode (F1)");
        searchField.getStyleClass().add("appTextField");
        searchField.setPrefWidth(290);

        for (Button button : new Button[]{refreshButton, addButton, removeButton, clearButton,
                addPaymentButton, payExactButton, holdButton, resumeButton, historyButton}) {
            button.getStyleClass().add("secondaryButton");
        }
        checkoutButton.getStyleClass().add("primaryButton");
        checkoutButton.setTooltip(new Tooltip("Simpan transaksi dan cetak struk"));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(8, title, spacer, searchField, refreshButton, historyButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(16, 18, 10, 18));
        toolbar.getStyleClass().add("master-toolbar");
        return toolbar;
    }

    private SplitPane center() {
        VBox productPane = productPane();
        VBox salePane = salePane();
        ScrollPane saleScroll = new ScrollPane(salePane);
        saleScroll.setFitToWidth(true);
        saleScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        SplitPane split = new SplitPane(productPane, saleScroll);
        split.setDividerPositions(0.46);
        VBox.setVgrow(split, Priority.ALWAYS);
        HBox.setHgrow(split, Priority.ALWAYS);
        split.setPadding(new Insets(0, 12, 0, 12));
        return split;
    }

    private VBox productPane() {
        productTable.getColumns().addAll(
                TableColumns.column("SKU", Product::sku),
                TableColumns.column("Nama", Product::name),
                TableColumns.column("Barcode", Product::barcode),
                TableColumns.column("Harga", product -> MoneyUtil.format(product.sellingPrice())),
                TableColumns.column("Stok", Product::stockQuantity));
        productTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        productTable.setPlaceholder(new Label("Produk aktif akan tampil di sini."));
        VBox.setVgrow(productTable, Priority.ALWAYS);

        for (TextField field : new TextField[]{quantityField}) {
            field.getStyleClass().add("appTextField");
            field.setPrefWidth(70);
        }
        variantCombo.getStyleClass().add("appChoiceBox");
        variantCombo.setMaxWidth(Double.MAX_VALUE);
        variantCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(ProductVariant variant) {
                return variant == null ? "Produk utama" : variant.name();
            }

            @Override
            public ProductVariant fromString(String string) {
                return null;
            }
        });

        GridPane grid = new GridPane();
        grid.getStyleClass().add("master-form-grid");
        grid.setHgap(10);
        grid.setVgap(4);
        Forms.add(grid, 0, 0, "Jumlah", quantityField);
        Forms.add(grid, 1, 0, "Varian", variantCombo);
        HBox buttons = new HBox(8, addButton, removeButton, clearButton);

        VBox pane = new VBox(8, new Label("Daftar produk"), productTable, grid, buttons);
        pane.getStyleClass().add("master-form");
        pane.setPadding(new Insets(10));
        return pane;
    }

    private VBox salePane() {
        cartTable.getColumns().addAll(
                TableColumns.column("Produk", CartItem::name),
                TableColumns.column("Qty", CartItem::quantity),
                TableColumns.column("Harga", item -> MoneyUtil.format(item.unitPrice())),
                TableColumns.column("Subtotal", item -> MoneyUtil.format(item.unitPrice() * item.quantity())));
        cartTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        cartTable.setPlaceholder(new Label("Keranjang kosong. Pilih produk lalu klik Tambah."));
        cartTable.setPrefHeight(190);

        paymentTable.getColumns().addAll(
                TableColumns.column("Metode", payment -> PaymentMethod.labelOf(payment.method())),
                TableColumns.column("Nominal", payment -> MoneyUtil.format(payment.amount())),
                TableColumns.column("Referensi", PaymentInput::referenceNo));
        paymentTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        paymentTable.setPlaceholder(new Label("Belum ada pembayaran."));
        paymentTable.setPrefHeight(100);

        for (TextField field : new TextField[]{paymentAmountField, paymentReferenceField,
                discountField, roundingField, notesField}) {
            field.getStyleClass().add("appTextField");
        }
        paymentMethodCombo.getStyleClass().add("appChoiceBox");
        paymentMethodCombo.setMaxWidth(Double.MAX_VALUE);
        paymentMethodCombo.getItems().addAll(Arrays.stream(PaymentMethod.values())
                .map(PaymentMethod::code).toList());

        GridPane totals = new GridPane();
        totals.getStyleClass().add("master-form-grid");
        totals.setHgap(14);
        totals.setVgap(2);
        Forms.add(totals, 0, 0, "Subtotal", subtotalLabel);
        Forms.add(totals, 1, 0, "Diskon", discountLabel);
        Forms.add(totals, 0, 1, "Pajak", taxLabel);
        Forms.add(totals, 1, 1, "Total", totalLabel);
        Forms.add(totals, 0, 2, "Dibayar", paidLabel);
        Forms.add(totals, 1, 2, "Selisih", remainingLabel);

        GridPane paymentForm = new GridPane();
        paymentForm.getStyleClass().add("master-form-grid");
        paymentForm.setHgap(10);
        paymentForm.setVgap(4);
        Forms.add(paymentForm, 0, 0, "Metode", paymentMethodCombo);
        Forms.add(paymentForm, 1, 0, "Nominal (Rp)", paymentAmountField);
        Forms.add(paymentForm, 0, 1, "Referensi", paymentReferenceField);
        Forms.add(paymentForm, 1, 1, "Catatan", notesField);
        Forms.add(paymentForm, 0, 2, "Diskon (Rp)", discountField);
        Forms.add(paymentForm, 1, 2, "Pembulatan (Rp)", roundingField);

        HBox paymentButtons = new HBox(8, addPaymentButton, payExactButton);
        HBox actionButtons = new HBox(8, checkoutButton, holdButton, resumeButton);

        VBox pane = new VBox(10,
                new Label("Keranjang"), cartTable,
                new Label("Ringkasan"), totals,
                new Label("Pembayaran"), paymentForm, paymentButtons, paymentTable, actionButtons);
        pane.getStyleClass().add("master-form");
        pane.setPadding(new Insets(10));
        return pane;
    }

    private HBox statusBar() {
        HBox bar = new HBox(14, statusLabel, errorLabel);
        bar.getStyleClass().add("master-status-bar");
        bar.setPadding(new Insets(6, 20, 12, 20));
        HBox.setHgrow(statusLabel, Priority.ALWAYS);
        return bar;
    }

    public Parent root() {
        return root;
    }

    public AppContext context() {
        return context;
    }

    public PosViewModel viewModel() {
        return viewModel;
    }
}
