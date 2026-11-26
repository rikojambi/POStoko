package com.umkm.smartpos.presentation.inventory;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.PurchaseDetail;
import com.umkm.smartpos.domain.model.PurchaseItem;
import com.umkm.smartpos.domain.model.Sale;
import com.umkm.smartpos.domain.model.StockOpname;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

/** Mengikat input layar inventori ke ViewModel; aturan bisnis tetap di service layer. */
public final class InventoryController {

    private final AppContext context;
    private final InventoryViewModel viewModel;
    private final InventoryView view;

    public InventoryController(AppContext context, InventoryViewModel viewModel, InventoryView view) {
        this.context = context;
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        for (Button button : view.refreshButtons) {
            button.setOnAction(event -> viewModel.refresh());
        }
        for (Label label : view.statusLabels) {
            label.textProperty().bind(viewModel.statusProperty());
        }
        for (Label label : view.errorLabels) {
            label.textProperty().bind(viewModel.errorProperty());
        }

        bindStock();
        bindPurchases();
        bindOpname();
        bindReturns();
    }

    private void bindStock() {
        view.stockTable.setItems(viewModel.stockRows());
        view.movementTable.setItems(viewModel.movements());
        view.adjustButton.setOnAction(event -> {
            Long productId = selectedProductId(view.stockProductCombo.getValue());
            if (productId == null) {
                fail("Pilih produk terlebih dahulu.");
                return;
            }
            long quantity = parse(view.adjustQuantityField.getText(), "Jumlah penyesuaian");
            viewModel.adjust(productId, null, quantity, view.adjustReasonField.getText());
        });
        view.movementFilterButton.setOnAction(event ->
                viewModel.filterMovements(selectedProductId(view.stockProductCombo.getValue())));
        view.adjustButton.disableProperty().bind(viewModel.canStockEditProperty().not());
    }

    private void bindPurchases() {
        view.purchaseTable.setItems(viewModel.purchases());
        view.purchaseItemTable.setItems(viewModel.purchaseItems());
        view.purchaseTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> viewModel.selectPurchase(value));

        view.createPurchaseButton.setOnAction(event -> {
            if (view.supplierCombo.getValue() == null) {
                fail("Pilih supplier terlebih dahulu.");
                return;
            }
            Long productId = selectedProductId(view.purchaseProductCombo.getValue());
            if (productId == null) {
                fail("Pilih produk terlebih dahulu.");
                return;
            }
            viewModel.createPurchase(view.supplierCombo.getValue().id(), productId,
                    parse(view.purchaseQtyField.getText(), "Jumlah"),
                    parse(view.purchaseCostField.getText(), "Harga beli"),
                    parse(view.purchaseDiscountField.getText(), "Diskon"),
                    parse(view.purchaseTaxField.getText(), "Pajak"),
                    view.purchaseNotesField.getText());
        });
        view.receiveButton.setOnAction(event -> {
            PurchaseDetail purchase = view.purchaseTable.getSelectionModel().getSelectedItem();
            PurchaseItem item = view.purchaseItemTable.getSelectionModel().getSelectedItem();
            if (purchase == null || item == null) {
                fail("Pilih pesanan dan barang yang akan diterima.");
                return;
            }
            viewModel.receivePurchase(purchase.purchase().id(), item.id(),
                    parse(view.receiveQtyField.getText(), "Jumlah terima"));
        });
        view.createPurchaseButton.disableProperty().bind(viewModel.canPurchaseEditProperty().not());
        view.receiveButton.disableProperty().bind(viewModel.canPurchaseEditProperty().not());
    }

    private void bindOpname() {
        view.opnameTable.setItems(viewModel.opnames());
        view.opnameItemTable.setItems(viewModel.opnameItems());
        view.draftOpnameTable.setItems(viewModel.draftOpname());
        view.opnameTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> {
                    if (value != null) {
                        viewModel.selectOpname(value.id());
                    }
                });
        view.addDraftButton.setOnAction(event -> {
            Long productId = selectedProductId(view.opnameProductCombo.getValue());
            if (productId == null) {
                fail("Pilih produk terlebih dahulu.");
                return;
            }
            viewModel.addDraftOpname(productId,
                    parse(view.opnameActualField.getText(), "Jumlah fisik"),
                    view.opnameItemNotesField.getText());
        });
        view.clearDraftButton.setOnAction(event -> viewModel.clearDraftOpname());
        view.saveOpnameButton.setOnAction(event -> viewModel.saveOpname(view.opnameNotesField.getText()));
        view.completeOpnameButton.setOnAction(event -> {
            StockOpname selected = view.opnameTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                fail("Pilih opname yang akan diselesaikan.");
                return;
            }
            viewModel.completeOpname(selected.id());
        });
        view.addDraftButton.disableProperty().bind(viewModel.canOpnameProperty().not());
        view.saveOpnameButton.disableProperty().bind(viewModel.canOpnameProperty().not());
        view.completeOpnameButton.disableProperty().bind(viewModel.canOpnameProperty().not());
    }

    private void bindReturns() {
        view.returnTable.setItems(viewModel.returns());
        view.saleItemTable.setItems(viewModel.saleItems());
        view.returnItemCombo.setItems(viewModel.saleItems());
        view.saleCombo.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> {
                    if (value != null) {
                        viewModel.selectSale(value.id());
                    }
                });
        view.requestReturnButton.setOnAction(event -> {
            Sale sale = view.saleCombo.getValue();
            if (sale == null || view.returnItemCombo.getValue() == null) {
                fail("Pilih transaksi dan barang yang diretur.");
                return;
            }
            viewModel.requestReturn(sale.id(), view.returnItemCombo.getValue().id(),
                    parse(view.returnQtyField.getText(), "Jumlah retur"),
                    view.conditionCombo.getValue(), view.returnReasonField.getText());
        });
        view.approveReturnButton.setOnAction(event -> {
            var selected = view.returnTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                fail("Pilih retur yang akan disetujui.");
                return;
            }
            viewModel.approveReturn(selected.id());
        });
        view.approveReturnButton.disableProperty().bind(Bindings.createBooleanBinding(
                () -> view.returnTable.getSelectionModel().getSelectedItem() == null
                        || !"pending".equals(view.returnTable.getSelectionModel()
                                .getSelectedItem().status())
                        || !viewModel.canReturnApproveProperty().get(),
                view.returnTable.getSelectionModel().selectedItemProperty(),
                viewModel.canReturnApproveProperty()));
        view.requestReturnButton.disableProperty().bind(viewModel.canReturnCreateProperty().not());
    }

    private static Long selectedProductId(com.umkm.smartpos.domain.model.Product product) {
        return product == null ? null : product.id();
    }

    private long parse(String text, String field) {
        try {
            return ValidationUtil.parseLong(text, field);
        } catch (RuntimeException e) {
            fail(e.getMessage() == null ? field + " tidak valid." : e.getMessage());
            return 0;
        }
    }

    private void fail(String message) {
        viewModel.errorProperty().set(message);
    }
}
