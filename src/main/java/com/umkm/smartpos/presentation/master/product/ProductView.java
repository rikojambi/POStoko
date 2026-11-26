package com.umkm.smartpos.presentation.master.product;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Category;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.MasterScreen;
import com.umkm.smartpos.presentation.common.TableColumns;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Tampilan CRUD produk beserta varian. */
public final class ProductView {

    private final ProductViewModel viewModel;
    final MasterScreen screen;
    final TableView<Product> table = new TableView<>();
    final TextField skuField = new TextField();
    final TextField barcodeField = new TextField();
    final TextField nameField = new TextField();
    final TextField brandField = new TextField();
    final ComboBox<Category> categoryCombo = new ComboBox<>();
    final ComboBox<Unit> unitCombo = new ComboBox<>();
    final TextField purchaseField = new TextField();
    final TextField sellingField = new TextField();
    final TextField wholesaleField = new TextField();
    final TextField taxField = new TextField();
    final TextField stockField = new TextField();
    final TextField minStockField = new TextField();
    final TextField locationField = new TextField();
    final TextArea descriptionArea = new TextArea();
    final CheckBox activeCheck = new CheckBox("Aktif");
    final CheckBox expiryCheck = new CheckBox("Memiliki kedaluwarsa");
    final TableView<ProductVariant> variantTable = new TableView<>();
    final Button addVariantButton = new Button("Tambah varian");
    final Button editVariantButton = new Button("Ubah varian");
    final Button removeVariantButton = new Button("Hapus varian");
    final VBox form = new VBox(10);

    public ProductView(AppContext context) {
        this.viewModel = new ProductViewModel(context);
        this.screen = new MasterScreen("Produk", table, form);
        build();
        new ProductController(viewModel, this).bind();
    }

    private void build() {
        table.getColumns().addAll(
                TableColumns.column("SKU", Product::sku),
                TableColumns.column("Nama", Product::name),
                TableColumns.column("Kategori", product -> categoryName(product.categoryId())),
                TableColumns.column("Satuan", product -> unitName(product.unitId())),
                TableColumns.column("Harga jual", product -> MoneyUtil.format(product.sellingPrice())),
                TableColumns.column("Stok", Product::stockQuantity),
                TableColumns.column("Status", product -> product.active() ? "Aktif" : "Nonaktif"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(250);

        variantTable.getColumns().addAll(
                TableColumns.column("Nama", ProductVariant::name),
                TableColumns.column("SKU", ProductVariant::sku),
                TableColumns.column("Harga jual", variant -> MoneyUtil.format(variant.sellingPrice())),
                TableColumns.column("Stok", ProductVariant::stockQuantity),
                TableColumns.column("Status", variant -> variant.active() ? "Aktif" : "Nonaktif"));
        variantTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        variantTable.setPrefHeight(130);

        for (TextField field : new TextField[]{skuField, barcodeField, nameField, brandField,
                purchaseField, sellingField, wholesaleField, taxField, stockField,
                minStockField, locationField}) {
            field.getStyleClass().add("appTextField");
        }
        descriptionArea.setPrefRowCount(2);
        descriptionArea.getStyleClass().add("appTextField");
        categoryCombo.getStyleClass().add("appChoiceBox");
        unitCombo.getStyleClass().add("appChoiceBox");
        categoryCombo.setMaxWidth(Double.MAX_VALUE);
        unitCombo.setMaxWidth(Double.MAX_VALUE);
        categoryCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Category category) {
                return category == null ? "— tanpa kategori —" : category.name();
            }

            @Override
            public Category fromString(String string) {
                return null;
            }
        });
        unitCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Unit unit) {
                return unit == null ? "— pilih satuan —" : unit.code() + " — " + unit.name();
            }

            @Override
            public Unit fromString(String string) {
                return null;
            }
        });
        addVariantButton.getStyleClass().add("secondaryButton");
        editVariantButton.getStyleClass().add("secondaryButton");
        removeVariantButton.getStyleClass().add("secondaryButton");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("master-form-grid");
        grid.setHgap(12);
        grid.setVgap(4);
        Forms.add(grid, 0, 0, "SKU", skuField);
        Forms.add(grid, 1, 0, "Barcode", barcodeField);
        Forms.add(grid, 0, 1, "Nama produk", nameField);
        Forms.add(grid, 1, 1, "Merek", brandField);
        Forms.add(grid, 0, 2, "Kategori", categoryCombo);
        Forms.add(grid, 1, 2, "Satuan", unitCombo);
        Forms.add(grid, 0, 3, "Harga beli (Rp)", purchaseField);
        Forms.add(grid, 1, 3, "Harga jual (Rp)", sellingField);
        Forms.add(grid, 0, 4, "Harga grosir (Rp)", wholesaleField);
        Forms.add(grid, 1, 4, "Pajak (%)", taxField);
        Forms.add(grid, 0, 5, "Stok", stockField);
        Forms.add(grid, 1, 5, "Stok minimum", minStockField);
        Forms.add(grid, 0, 6, "Lokasi", locationField);
        Forms.add(grid, 1, 6, "Deskripsi", descriptionArea);
        HBox flags = new HBox(16, activeCheck, expiryCheck);
        grid.add(flags, 0, 7, 2, 1);

        VBox variantBox = new VBox(8,
                new Label("Varian produk"),
                variantTable,
                new HBox(8, addVariantButton, editVariantButton, removeVariantButton));
        variantBox.getStyleClass().add("form-section");

        form.getStyleClass().add("master-form");
        form.setPadding(new Insets(12));
        form.getChildren().addAll(grid, variantBox);
    }

    private String categoryName(Long id) {
        if (id == null) {
            return "—";
        }
        return viewModel.categories().stream().filter(c -> c.id() == id)
                .map(Category::name).findFirst().orElse("ID " + id);
    }

    private String unitName(long id) {
        return viewModel.units().stream().filter(u -> u.id() == id)
                .map(Unit::code).findFirst().orElse("ID " + id);
    }

    public Parent root() {
        return screen.root();
    }

    public MasterScreen screen() {
        return screen;
    }

    public ProductViewModel viewModel() {
        return viewModel;
    }
}
