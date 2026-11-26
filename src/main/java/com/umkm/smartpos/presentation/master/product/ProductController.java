package com.umkm.smartpos.presentation.master.product;

import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import javafx.beans.binding.Bindings;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;

/** Mengikat form produk dan varian ke ViewModel. */
public final class ProductController {

    private final ProductViewModel viewModel;
    private final ProductView view;

    public ProductController(ProductViewModel viewModel, ProductView view) {
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        FilteredList<Product> filtered = new FilteredList<>(viewModel.items(), this::matches);
        SortedList<Product> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(view.table.comparatorProperty());
        view.table.setItems(sorted);
        view.table.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> viewModel.select(value));

        view.screen.searchField.textProperty().bindBidirectional(viewModel.searchProperty());
        view.screen.searchField.textProperty().addListener((obs, old, value) -> filtered.setPredicate(this::matches));
        view.screen.refreshButton.setOnAction(event -> viewModel.refresh());
        view.screen.newButton.setOnAction(event -> viewModel.newItem());
        view.screen.saveButton.setOnAction(event -> viewModel.save());
        view.screen.deleteButton.setOnAction(event -> confirmArchive(viewModel.selectedProperty().get()));

        view.skuField.textProperty().bindBidirectional(viewModel.skuProperty());
        view.barcodeField.textProperty().bindBidirectional(viewModel.barcodeProperty());
        view.nameField.textProperty().bindBidirectional(viewModel.nameProperty());
        view.brandField.textProperty().bindBidirectional(viewModel.brandProperty());
        view.descriptionArea.textProperty().bindBidirectional(viewModel.descriptionProperty());
        view.purchaseField.textProperty().bindBidirectional(viewModel.purchasePriceProperty());
        view.sellingField.textProperty().bindBidirectional(viewModel.sellingPriceProperty());
        view.wholesaleField.textProperty().bindBidirectional(viewModel.wholesalePriceProperty());
        view.taxField.textProperty().bindBidirectional(viewModel.taxRateProperty());
        view.stockField.textProperty().bindBidirectional(viewModel.stockQuantityProperty());
        view.minStockField.textProperty().bindBidirectional(viewModel.minStockProperty());
        view.locationField.textProperty().bindBidirectional(viewModel.locationProperty());
        view.activeCheck.selectedProperty().bindBidirectional(viewModel.activeProperty());
        view.expiryCheck.selectedProperty().bindBidirectional(viewModel.hasExpiryProperty());
        view.categoryCombo.setItems(viewModel.categories());
        view.unitCombo.setItems(viewModel.units());
        view.categoryCombo.valueProperty().bindBidirectional(viewModel.categoryProperty());
        view.unitCombo.valueProperty().bindBidirectional(viewModel.unitProperty());

        view.variantTable.setItems(viewModel.variants());
        view.variantTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> viewModel.selectedVariantProperty().set(value));
        viewModel.selectedVariantProperty().addListener((obs, old, value) -> {
            if (value == null && view.variantTable.getSelectionModel().getSelectedItem() != null) {
                view.variantTable.getSelectionModel().clearSelection();
            }
        });
        view.addVariantButton.setOnAction(event -> {
            ProductVariant variant = VariantDialog.show(view.root().getScene().getWindow(), null);
            viewModel.addVariant(variant);
        });
        view.editVariantButton.setOnAction(event -> {
            ProductVariant selected = viewModel.selectedVariantProperty().get();
            if (selected == null) {
                viewModel.errorProperty().set("Pilih varian yang akan diubah.");
                return;
            }
            ProductVariant updated = VariantDialog.show(view.root().getScene().getWindow(), selected);
            if (updated != null) {
                viewModel.replaceVariant(selected, updated);
            }
        });
        view.removeVariantButton.setOnAction(event -> {
            ProductVariant selected = viewModel.selectedVariantProperty().get();
            if (selected == null) {
                viewModel.errorProperty().set("Pilih varian yang akan dihapus.");
                return;
            }
            viewModel.removeVariant(selected);
        });

        view.screen.statusLabel.textProperty().bind(viewModel.statusProperty());
        view.screen.errorLabel.textProperty().bind(viewModel.errorProperty());
        view.screen.errorLabel.visibleProperty().bind(Bindings.isNotEmpty(viewModel.errorProperty()));
        view.screen.errorLabel.managedProperty().bind(view.screen.errorLabel.visibleProperty());

        view.form.disableProperty().bind(viewModel.canManageProperty().not());
        view.screen.saveButton.disableProperty().bind(viewModel.canManageProperty().not());
        view.screen.newButton.disableProperty().bind(viewModel.canManageProperty().not());
        view.screen.deleteButton.disableProperty().bind(
                viewModel.canManageProperty().not().or(viewModel.selectedProperty().isNull()));

        viewModel.newItem();
    }

    private void confirmArchive(Product product) {
        if (product == null) {
            return;
        }
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(view.root().getScene().getWindow());
        alert.setTitle("Arsipkan produk");
        alert.setHeaderText("Arsipkan '" + product.name() + "'?");
        alert.setContentText("Produk tidak akan dihapus permanen dan tidak muncul lagi di daftar.");
        if (alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            viewModel.archive();
        }
    }

    private boolean matches(Product product) {
        String query = viewModel.searchProperty().get();
        if (query == null || query.isBlank()) {
            return true;
        }
        String needle = query.trim().toLowerCase();
        return contains(product.name(), needle) || contains(product.sku(), needle)
                || contains(product.barcode(), needle) || contains(product.brand(), needle);
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }
}
