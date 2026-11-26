package com.umkm.smartpos.presentation.pos;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Receipt;
import com.umkm.smartpos.domain.model.Sale;
import com.umkm.smartpos.presentation.common.TableColumns;
import com.umkm.smartpos.util.MoneyUtil;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** Riwayat transaksi beserta cetak ulang struk. */
public final class SalesHistoryDialog {

    private SalesHistoryDialog() {
    }

    public static void show(Window owner, AppContext context) {
        SalesHistoryViewModel viewModel = new SalesHistoryViewModel(context);
        TableView<Sale> table = new TableView<>();
        table.getColumns().addAll(
                TableColumns.column("Faktur", Sale::invoiceNo),
                TableColumns.column("Waktu", Sale::createdAt),
                TableColumns.column("Total", sale -> MoneyUtil.format(sale.totalAmount())),
                TableColumns.column("Status", Sale::status),
                TableColumns.column("Catatan", Sale::notes));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setItems(viewModel.sales());
        table.setPrefHeight(360);
        table.setPlaceholder(new Label("Belum ada transaksi."));

        TextField search = new TextField();
        search.setPromptText("Cari faktur atau catatan");
        search.getStyleClass().add("appTextField");
        search.textProperty().bindBidirectional(viewModel.searchProperty());
        search.textProperty().addListener((obs, old, value) -> viewModel.refresh());

        Button refresh = new Button("Muat ulang");
        Button receiptButton = new Button("Struk / cetak ulang");
        refresh.getStyleClass().add("secondaryButton");
        receiptButton.getStyleClass().add("primaryButton");
        receiptButton.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
        refresh.setOnAction(event -> viewModel.refresh());
        receiptButton.setOnAction(event -> {
            Sale selected = table.getSelectionModel().getSelectedItem();
            if (selected == null) {
                return;
            }
            Receipt receipt = viewModel.receipt(selected.id());
            if (receipt == null) {
                Alert alert = new Alert(Alert.AlertType.ERROR);
                alert.initOwner(owner);
                alert.setHeaderText(null);
                alert.setContentText(viewModel.errorProperty().get());
                alert.showAndWait();
            } else {
                ReceiptDialog.show(owner, receipt);
            }
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(8, search, refresh, spacer, receiptButton);
        toolbar.setPadding(new Insets(0, 0, 10, 0));
        Label error = new Label();
        error.getStyleClass().add("master-error");
        error.textProperty().bind(viewModel.errorProperty());
        error.visibleProperty().bind(Bindings.isNotEmpty(viewModel.errorProperty()));

        VBox content = new VBox(8, toolbar, table, error);
        content.setPadding(new Insets(12));
        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(owner);
        dialog.setTitle("Riwayat transaksi");
        dialog.setHeaderText(null);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.setResizable(true);
        dialog.showAndWait();
    }
}
