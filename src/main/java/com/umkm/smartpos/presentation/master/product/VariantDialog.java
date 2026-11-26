package com.umkm.smartpos.presentation.master.product;

import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.stage.Window;

/** Dialog tambah/ubah varian produk. */
public final class VariantDialog {

    private VariantDialog() {
    }

    public static ProductVariant show(Window owner, ProductVariant existing) {
        Dialog<ProductVariant> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle(existing == null ? "Tambah varian" : "Ubah varian");
        dialog.setHeaderText("Harga dan stok varian disimpan bersama produk.");

        TextField sku = new TextField(existing == null ? "" : text(existing.sku()));
        TextField barcode = new TextField(existing == null ? "" : text(existing.barcode()));
        TextField name = new TextField(existing == null ? "" : existing.name());
        TextField purchase = new TextField(existing == null ? "0" : String.valueOf(existing.purchasePrice()));
        TextField selling = new TextField(existing == null ? "0" : String.valueOf(existing.sellingPrice()));
        TextField wholesale = new TextField(existing == null ? "0" : String.valueOf(existing.wholesalePrice()));
        TextField stock = new TextField(existing == null ? "0" : String.valueOf(existing.stockQuantity()));
        TextField minStock = new TextField(existing == null ? "0" : String.valueOf(existing.minStock()));
        CheckBox active = new CheckBox("Aktif");
        active.setSelected(existing == null || existing.active());
        Label error = new Label();
        error.getStyleClass().add("master-error");

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.setPadding(new Insets(16));
        grid.add(new Label("SKU varian"), 0, 0);
        grid.add(sku, 1, 0);
        grid.add(new Label("Barcode"), 0, 1);
        grid.add(barcode, 1, 1);
        grid.add(new Label("Nama varian"), 0, 2);
        grid.add(name, 1, 2);
        grid.add(new Label("Harga beli"), 0, 3);
        grid.add(purchase, 1, 3);
        grid.add(new Label("Harga jual"), 0, 4);
        grid.add(selling, 1, 4);
        grid.add(new Label("Harga grosir"), 0, 5);
        grid.add(wholesale, 1, 5);
        grid.add(new Label("Stok"), 0, 6);
        grid.add(stock, 1, 6);
        grid.add(new Label("Stok minimum"), 0, 7);
        grid.add(minStock, 1, 7);
        grid.add(active, 1, 8);
        grid.add(error, 0, 9, 2, 1);

        dialog.getDialogPane().setContent(grid);
        ButtonType save = new ButtonType("Simpan varian", ButtonType.OK.getButtonData());
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);
        Button saveButton = (Button) dialog.getDialogPane().lookupButton(save);
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            try {
                ValidationUtil.requireText(name.getText(), "Nama varian", 100);
                ValidationUtil.parseLong(purchase.getText(), "Harga beli");
                ValidationUtil.parseLong(selling.getText(), "Harga jual");
                ValidationUtil.parseLong(wholesale.getText(), "Harga grosir");
                ValidationUtil.parseLong(stock.getText(), "Stok");
                ValidationUtil.parseLong(minStock.getText(), "Stok minimum");
                error.setText("");
            } catch (RuntimeException e) {
                error.setText(e.getMessage() == null ? "Input varian tidak valid." : e.getMessage());
                event.consume();
            }
        });
        dialog.setResultConverter(button -> {
            if (button != save) {
                return null;
            }
            return new ProductVariant(
                    existing == null ? 0 : existing.id(),
                    existing == null ? 0 : existing.productId(),
                    ValidationUtil.nullable(sku.getText()),
                    ValidationUtil.nullable(barcode.getText()),
                    ValidationUtil.requireText(name.getText(), "Nama varian", 100),
                    existing == null ? null : existing.optionsJson(),
                    ValidationUtil.parseLong(purchase.getText(), "Harga beli"),
                    ValidationUtil.parseLong(selling.getText(), "Harga jual"),
                    ValidationUtil.parseLong(wholesale.getText(), "Harga grosir"),
                    ValidationUtil.parseLong(stock.getText(), "Stok"),
                    ValidationUtil.parseLong(minStock.getText(), "Stok minimum"),
                    active.isSelected(),
                    existing == null ? "" : existing.createdAt(),
                    existing == null ? "" : existing.updatedAt());
        });
        return dialog.showAndWait().orElse(null);
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
