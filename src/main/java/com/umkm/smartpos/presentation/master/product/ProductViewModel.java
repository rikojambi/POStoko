package com.umkm.smartpos.presentation.master.product;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.business.master.ProductService;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.Category;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** State dan aksi layar produk, termasuk daftar varian yang sedang diedit. */
public final class ProductViewModel {

    private final AppContext context;
    private final ProductService service;
    private final ObservableList<Product> items = FXCollections.observableArrayList();
    private final ObservableList<Category> categories = FXCollections.observableArrayList();
    private final ObservableList<Unit> units = FXCollections.observableArrayList();
    private final ObservableList<ProductVariant> variants = FXCollections.observableArrayList();

    private final StringProperty search = new SimpleStringProperty();
    private final StringProperty sku = new SimpleStringProperty();
    private final StringProperty barcode = new SimpleStringProperty();
    private final StringProperty name = new SimpleStringProperty();
    private final StringProperty brand = new SimpleStringProperty();
    private final StringProperty description = new SimpleStringProperty();
    private final StringProperty purchasePrice = new SimpleStringProperty("0");
    private final StringProperty sellingPrice = new SimpleStringProperty("0");
    private final StringProperty wholesalePrice = new SimpleStringProperty("0");
    private final StringProperty stockQuantity = new SimpleStringProperty("0");
    private final StringProperty minStock = new SimpleStringProperty("0");
    private final StringProperty location = new SimpleStringProperty();
    private final StringProperty taxRate = new SimpleStringProperty("0");
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final ObjectProperty<Category> category = new SimpleObjectProperty<>();
    private final ObjectProperty<Unit> unit = new SimpleObjectProperty<>();
    private final ObjectProperty<Product> selected = new SimpleObjectProperty<>();
    private final ObjectProperty<ProductVariant> selectedVariant = new SimpleObjectProperty<>();
    private final BooleanProperty active = new SimpleBooleanProperty(true);
    private final BooleanProperty hasExpiry = new SimpleBooleanProperty(false);
    private final BooleanProperty canManage = new SimpleBooleanProperty(false);

    public ProductViewModel(AppContext context) {
        this.context = context;
        this.service = context.products();
        this.canManage.set(context.permissions().has(context.session().user(), PermissionCode.PRODUCT_CREATE)
                || context.permissions().has(context.session().user(), PermissionCode.PRODUCT_EDIT));
        refresh();
    }

    public void refresh() {
        error.set("");
        try {
            items.setAll(service.list(context.session().user(), search.get(), true));
            categories.setAll(context.categories().list(context.session().user()));
            units.setAll(context.units().list(context.session().user()));
            status.set(items.size() + " produk ditemukan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal memuat produk."));
        }
    }

    public void select(Product product) {
        selected.set(product);
        if (product == null) {
            clearForm();
            return;
        }
        sku.set(product.sku());
        barcode.set(product.barcode() == null ? "" : product.barcode());
        name.set(product.name());
        brand.set(product.brand() == null ? "" : product.brand());
        description.set(product.description() == null ? "" : product.description());
        purchasePrice.set(String.valueOf(product.purchasePrice()));
        sellingPrice.set(String.valueOf(product.sellingPrice()));
        wholesalePrice.set(String.valueOf(product.wholesalePrice()));
        stockQuantity.set(String.valueOf(product.stockQuantity()));
        minStock.set(String.valueOf(product.minStock()));
        location.set(product.location() == null ? "" : product.location());
        taxRate.set(String.valueOf(product.taxRate()));
        active.set(product.active());
        hasExpiry.set(product.hasExpiry());
        category.set(categories.stream().filter(c -> c.id() == (product.categoryId() == null ? -1 : product.categoryId()))
                .findFirst().orElse(null));
        unit.set(units.stream().filter(u -> u.id() == product.unitId()).findFirst().orElse(null));
        status.set("Mengubah produk: " + product.name());
        try {
            variants.setAll(service.variants(context.session().user(), product.id()));
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal memuat varian produk."));
        }
    }

    public void newItem() {
        selected.set(null);
        clearForm();
        status.set("Produk baru.");
    }

    public void addVariant(ProductVariant variant) {
        if (variant == null) {
            return;
        }
        variants.add(variant);
        status.set("Varian ditambahkan. Simpan produk untuk menyimpan perubahan.");
    }

    public void replaceVariant(ProductVariant oldVariant, ProductVariant newVariant) {
        if (oldVariant == null || newVariant == null) {
            return;
        }
        int index = variants.indexOf(oldVariant);
        if (index >= 0) {
            variants.set(index, newVariant);
        } else {
            variants.add(newVariant);
        }
        status.set("Varian diperbarui. Simpan produk untuk menyimpan perubahan.");
    }

    public void removeVariant(ProductVariant variant) {
        if (variant == null) {
            return;
        }
        variants.remove(variant);
        selectedVariant.set(null);
        status.set("Varian dihapus dari daftar. Simpan produk untuk menerapkan.");
    }

    public void save() {
        error.set("");
        try {
            Product saved = service.save(context.session().user(), current(), variants);
            refresh();
            select(saved);
            status.set("Produk '" + saved.name() + "' disimpan beserta " + variants.size() + " varian.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menyimpan produk."));
        }
    }

    public void archive() {
        Product product = selected.get();
        if (product == null || product.id() == 0) {
            error.set("Pilih produk yang akan diarsipkan.");
            return;
        }
        error.set("");
        try {
            service.archive(context.session().user(), product.id());
            newItem();
            refresh();
            status.set("Produk '" + product.name() + "' diarsipkan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal mengarsipkan produk."));
        }
    }

    private Product current() {
        long id = selected.get() == null ? 0 : selected.get().id();
        Unit chosenUnit = unit.get();
        return new Product(
                id, 1, sku.get(), barcode.get(), name.get(),
                category.get() == null ? null : category.get().id(),
                brand.get(), description.get(),
                chosenUnit == null ? 0 : chosenUnit.id(),
                ValidationUtil.parseLong(purchasePrice.get(), "Harga beli"),
                ValidationUtil.parseLong(sellingPrice.get(), "Harga jual"),
                ValidationUtil.parseLong(wholesalePrice.get(), "Harga grosir"),
                ValidationUtil.parseLong(stockQuantity.get(), "Stok"),
                ValidationUtil.parseLong(minStock.get(), "Stok minimum"),
                location.get(), active.get(),
                ValidationUtil.parseDouble(taxRate.get(), "Pajak"),
                hasExpiry.get(),
                selected.get() == null ? "" : selected.get().createdAt(),
                selected.get() == null ? "" : selected.get().updatedAt());
    }

    private void clearForm() {
        sku.set("");
        barcode.set("");
        name.set("");
        brand.set("");
        description.set("");
        purchasePrice.set("0");
        sellingPrice.set("0");
        wholesalePrice.set("0");
        stockQuantity.set("0");
        minStock.set("0");
        location.set("");
        taxRate.set("0");
        active.set(true);
        hasExpiry.set(false);
        category.set(null);
        unit.set(null);
        variants.clear();
        selectedVariant.set(null);
    }

    private String message(RuntimeException e, String fallback) {
        return e.getMessage() == null || e.getMessage().isBlank() ? fallback : e.getMessage();
    }

    public ObservableList<Product> items() {
        return items;
    }

    public ObservableList<Category> categories() {
        return categories;
    }

    public ObservableList<Unit> units() {
        return units;
    }

    public ObservableList<ProductVariant> variants() {
        return variants;
    }

    public StringProperty searchProperty() {
        return search;
    }

    public StringProperty skuProperty() {
        return sku;
    }

    public StringProperty barcodeProperty() {
        return barcode;
    }

    public StringProperty nameProperty() {
        return name;
    }

    public StringProperty brandProperty() {
        return brand;
    }

    public StringProperty descriptionProperty() {
        return description;
    }

    public StringProperty purchasePriceProperty() {
        return purchasePrice;
    }

    public StringProperty sellingPriceProperty() {
        return sellingPrice;
    }

    public StringProperty wholesalePriceProperty() {
        return wholesalePrice;
    }

    public StringProperty stockQuantityProperty() {
        return stockQuantity;
    }

    public StringProperty minStockProperty() {
        return minStock;
    }

    public StringProperty locationProperty() {
        return location;
    }

    public StringProperty taxRateProperty() {
        return taxRate;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public ObjectProperty<Category> categoryProperty() {
        return category;
    }

    public ObjectProperty<Unit> unitProperty() {
        return unit;
    }

    public ObjectProperty<Product> selectedProperty() {
        return selected;
    }

    public ObjectProperty<ProductVariant> selectedVariantProperty() {
        return selectedVariant;
    }

    public BooleanProperty activeProperty() {
        return active;
    }

    public BooleanProperty hasExpiryProperty() {
        return hasExpiry;
    }

    public BooleanProperty canManageProperty() {
        return canManage;
    }
}
