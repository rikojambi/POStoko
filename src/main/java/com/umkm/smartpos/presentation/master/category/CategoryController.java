package com.umkm.smartpos.presentation.master.category;

import com.umkm.smartpos.domain.model.Category;
import javafx.beans.binding.Bindings;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;

/** Mengikat form dan tabel kategori ke ViewModel. */
public final class CategoryController {

    private final CategoryViewModel viewModel;
    private final CategoryView view;

    public CategoryController(CategoryViewModel viewModel, CategoryView view) {
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        FilteredList<Category> filtered = new FilteredList<>(viewModel.items(), this::matches);
        SortedList<Category> sorted = new SortedList<>(filtered);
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
        view.iconField.textProperty().bindBidirectional(viewModel.iconProperty());
        view.sortField.textProperty().bindBidirectional(viewModel.sortOrderProperty());
        view.activeCheck.selectedProperty().bindBidirectional(viewModel.activeProperty());
        view.parentCombo.setItems(viewModel.parentOptions());
        view.parentCombo.valueProperty().bindBidirectional(viewModel.parentProperty());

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

    private boolean matches(Category category) {
        String query = viewModel.searchProperty().get();
        if (query == null || query.isBlank()) {
            return true;
        }
        String needle = query.trim().toLowerCase();
        return contains(category.name(), needle) || contains(category.code(), needle);
    }

    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }
}
