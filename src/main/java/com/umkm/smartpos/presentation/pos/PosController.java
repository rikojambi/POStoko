package com.umkm.smartpos.presentation.pos;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Receipt;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.util.MoneyUtil;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.binding.Bindings;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/** Mengikat input kasir ke ViewModel; seluruh logika bisnis ada di service layer. */
public final class PosController {

    private final AppContext context;
    private final PosViewModel viewModel;
    private final PosView view;

    public PosController(AppContext context, PosViewModel viewModel, PosView view) {
        this.context = context;
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        view.productTable.setItems(viewModel.filteredProducts());
        view.productTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> viewModel.selectProduct(value));

        view.searchField.textProperty().bindBidirectional(viewModel.searchProperty());
        view.searchField.textProperty().addListener((obs, old, value) -> viewModel.applyFilter());
        view.searchField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) {
                viewModel.addSelectedProduct();
                event.consume();
            }
        });
        view.quantityField.textProperty().bindBidirectional(viewModel.quantityTextProperty());
        view.discountField.textProperty().bindBidirectional(viewModel.discountTextProperty());
        view.roundingField.textProperty().bindBidirectional(viewModel.roundingTextProperty());
        view.notesField.textProperty().bindBidirectional(viewModel.notesProperty());
        view.variantCombo.setItems(viewModel.variants());
        view.variantCombo.valueProperty().bindBidirectional(viewModel.selectedVariantProperty());

        view.cartTable.setItems(viewModel.cart());
        view.paymentTable.setItems(viewModel.payments());
        view.paymentMethodCombo.getSelectionModel().selectFirst();

        view.refreshButton.setOnAction(event -> viewModel.refresh());
        view.addButton.setOnAction(event -> viewModel.addSelectedProduct());
        view.removeButton.setOnAction(event -> viewModel.removeCartItem(
                view.cartTable.getSelectionModel().getSelectedItem()));
        view.clearButton.setOnAction(event -> {
            if (confirm("Kosongkan keranjang?", "Semua item dan pembayaran akan dihapus.")) {
                viewModel.clearCart();
            }
        });
        view.addPaymentButton.setOnAction(event -> addPayment());
        view.payExactButton.setOnAction(event -> viewModel.payExact());
        view.holdButton.setOnAction(event -> {
            if (viewModel.hold() != null) {
                showHolds();
            }
        });
        view.resumeButton.setOnAction(event -> showHolds());
        view.historyButton.setOnAction(event ->
                SalesHistoryDialog.show(view.root().getScene().getWindow(), context));
        view.checkoutButton.setOnAction(event -> checkout());

        bindMoney(view.subtotalLabel, viewModel.subtotalProperty());
        bindMoney(view.discountLabel, viewModel.discountProperty());
        bindMoney(view.taxLabel, viewModel.taxProperty());
        bindMoney(view.totalLabel, viewModel.totalProperty());
        bindMoney(view.paidLabel, viewModel.paidProperty());
        bindMoney(view.remainingLabel, viewModel.remainingProperty());

        view.statusLabel.textProperty().bind(viewModel.statusProperty());
        view.errorLabel.textProperty().bind(viewModel.errorProperty());
        view.errorLabel.visibleProperty().bind(Bindings.isNotEmpty(viewModel.errorProperty()));
        view.errorLabel.managedProperty().bind(view.errorLabel.visibleProperty());

        view.addButton.disableProperty().bind(viewModel.canCreateProperty().not());
        view.checkoutButton.disableProperty().bind(viewModel.canCreateProperty().not());
        view.holdButton.disableProperty().bind(viewModel.canCreateProperty().not());
        view.resumeButton.disableProperty().bind(viewModel.canCreateProperty().not());
        view.addPaymentButton.disableProperty().bind(viewModel.canCreateProperty().not());
        view.payExactButton.disableProperty().bind(viewModel.canCreateProperty().not());

        view.root().addEventFilter(KeyEvent.KEY_PRESSED, this::handleShortcut);
    }

    private void bindMoney(javafx.scene.control.Label label,
                           javafx.beans.property.LongProperty property) {
        label.textProperty().bind(Bindings.createStringBinding(
                () -> MoneyUtil.format(property.get()), property));
    }

    private void addPayment() {
        long amount = ValidationUtil.parseLong(view.paymentAmountField.getText(), "Nominal pembayaran");
        viewModel.addPayment(view.paymentMethodCombo.getValue(), amount,
                view.paymentReferenceField.getText());
        if (viewModel.errorProperty().get().isEmpty()) {
            view.paymentAmountField.clear();
            view.paymentReferenceField.clear();
        }
    }

    private void checkout() {
        SaleDetail detail = viewModel.checkout();
        if (detail == null) {
            return;
        }
        try {
            Receipt receipt = context.receipts().build(context.session().user(), detail.sale().id());
            ReceiptDialog.show(view.root().getScene().getWindow(), receipt);
        } catch (RuntimeException e) {
            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.initOwner(view.root().getScene().getWindow());
            alert.setHeaderText(null);
            alert.setContentText("Transaksi tersimpan, tetapi struk tidak dapat dibuka: " + e.getMessage());
            alert.showAndWait();
        }
    }

    private void showHolds() {
        HoldDialog.show(view.root().getScene().getWindow(), viewModel.holds(), viewModel::resume,
                viewModel::cancelHold);
    }

    private void handleShortcut(KeyEvent event) {
        if (event.getCode() == KeyCode.F1) {
            view.searchField.requestFocus();
            event.consume();
        } else if (event.getCode() == KeyCode.F2 && event.isControlDown()) {
            viewModel.addSelectedProduct();
            event.consume();
        } else if (event.getCode() == KeyCode.F2) {
            showHolds();
            event.consume();
        } else if (event.getCode() == KeyCode.ENTER && event.isControlDown()) {
            checkout();
            event.consume();
        } else if (event.getCode() == KeyCode.DELETE
                && view.cartTable.isFocused()) {
            viewModel.removeCartItem(view.cartTable.getSelectionModel().getSelectedItem());
            event.consume();
        }
    }

    private boolean confirm(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(view.root().getScene().getWindow());
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        return alert.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK;
    }
}
