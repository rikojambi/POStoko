package com.umkm.smartpos.presentation.master.supplier;

import com.umkm.smartpos.domain.model.Supplier;
import javafx.beans.binding.Bindings;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;

/** Mengikat form dan tabel supplier ke ViewModel. */
public final class SupplierController {

    private final SupplierViewModel viewModel;
    private final SupplierView view;

    public SupplierController(SupplierViewModel viewModel, SupplierView view) {
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        FilteredList<Supplier> filtered = new FilteredList<>(viewModel.items(), this::matches);
        SortedList<Supplier> sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(view.table.comparatorProperty());
        view.table.setItems(sorted);
        view.table.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> viewModel.select(value));

        view.screen.searchField.textProperty().bindBidirectional(viewModel.searchProperty());
        view.screen.searchField.textProperty().addListener((obs, old, value) -> filtered.setPredicate(this::matches));
        view.screen.refreshButton.setOnAction(event -> viewModel.refresh());
        view.screen.newButton.setOnAction(event -> viewModel.newItem());
        view.screen.saveButton.setOnAction(event -> viewModel.save());
        view.screen.deleteButton.setOnAction(event -> viewModel.archive());

        view.codeField.textProperty().bindBidirectional(viewModel.codeProperty());
        view.nameField.textProperty().bindBidirectional(viewModel.nameProperty());
        view.contactField.textProperty().bindBidirectional(viewModel.contactNameProperty());
        view.phoneField.textProperty().bindBidirectional(viewModel.phoneProperty());
        view.emailField.textProperty().bindBidirectional(viewModel.emailProperty());
        view.termField.textProperty().bindBidirectional(viewModel.paymentTermProperty());
        view.addressField.textProperty().bindBidirectional(viewModel.addressProperty());
        view.notesArea.textProperty().bindBidirectional(viewModel.notesProperty());
        view.activeCheck.selectedProperty().bindBidirectional(viewModel.activeProperty());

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

    private boolean matches(Supplier supplier) {
        String query = viewModel.searchProperty().get();
        if (query == null || query.isBlank()) {
            return true;
        }
        String needle = query.trim().toLowerCase();
        return contains(supplier.name(), needle) || contains(supplier.code(), needle)
                || contains(supplier.phone(), needle);
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }
}
