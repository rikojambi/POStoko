package com.umkm.smartpos.presentation.pos;

import com.umkm.smartpos.domain.model.SaleHold;
import com.umkm.smartpos.presentation.common.TableColumns;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.TableView;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Consumer;

/** Daftar keranjang tertunda: lanjutkan atau batalkan. */
public final class HoldDialog {

    private HoldDialog() {
    }

    public static void show(Window owner, List<SaleHold> holds,
                            Consumer<Long> onResume, Consumer<Long> onCancel) {
        TableView<SaleHold> table = new TableView<>();
        table.getColumns().addAll(
                TableColumns.column("No", SaleHold::holdNo),
                TableColumns.column("Dibuat", SaleHold::createdAt),
                TableColumns.column("Catatan", SaleHold::notes));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(240);
        table.getItems().setAll(holds);
        table.setPlaceholder(new javafx.scene.control.Label("Tidak ada keranjang tertunda."));

        Button resumeButton = new Button("Lanjutkan");
        Button cancelButton = new Button("Batalkan");
        resumeButton.getStyleClass().add("primaryButton");
        cancelButton.getStyleClass().add("secondaryButton");
        resumeButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        cancelButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        resumeButton.setOnAction(event -> {
            SaleHold selected = table.getSelectionModel().getSelectedItem();
            if (selected != null && confirm(owner, "Lanjutkan " + selected.holdNo() + "?",
                    "Keranjang tersimpan akan dimuat kembali.")) {
                onResume.accept(selected.id());
                table.getItems().remove(selected);
            }
        });
        cancelButton.setOnAction(event -> {
            SaleHold selected = table.getSelectionModel().getSelectedItem();
            if (selected != null && confirm(owner, "Batalkan " + selected.holdNo() + "?",
                    "Keranjang tertunda tidak dapat dilanjutkan lagi.")) {
                onCancel.accept(selected.id());
                table.getItems().remove(selected);
            }
        });

        javafx.scene.layout.VBox content = new javafx.scene.layout.VBox(10, table,
                new javafx.scene.layout.HBox(8, resumeButton, cancelButton));
        content.setPadding(new Insets(12));
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Keranjang tertunda");
        dialog.setHeaderText(null);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.setResizable(true);
        dialog.showAndWait();
    }

    private static boolean confirm(Window owner, String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(owner);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }
}
