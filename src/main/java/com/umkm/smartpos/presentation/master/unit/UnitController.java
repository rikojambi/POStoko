package com.umkm.smartpos.presentation.master.unit;

import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.domain.model.UnitConversion;
import javafx.beans.binding.Bindings;

/** Mengikat form dan tabel satuan ke ViewModel. */
public final class UnitController {

    private final UnitViewModel viewModel;
    private final UnitView view;

    public UnitController(UnitViewModel viewModel, UnitView view) {
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        view.table.setItems(viewModel.items());
        view.table.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> viewModel.select(value));
        view.conversionTable.setItems(viewModel.conversions());
        view.conversionTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, old, value) -> {
                    if (value != null) {
                        viewModel.fromUnitProperty().set(findUnit(value.fromUnitId()));
                        viewModel.toUnitProperty().set(findUnit(value.toUnitId()));
                        viewModel.factorProperty().set(String.valueOf(value.factor()));
                    }
                });

        view.screen.refreshButton.setOnAction(event -> viewModel.refresh());
        view.screen.newButton.setOnAction(event -> viewModel.newItem());
        view.screen.saveButton.setOnAction(event -> viewModel.save());
        view.screen.deleteButton.setOnAction(event -> viewModel.deactivate());
        view.saveConversionButton.setOnAction(event -> viewModel.saveConversion());
        view.deleteConversionButton.setOnAction(event -> {
            UnitConversion selected = view.conversionTable.getSelectionModel().getSelectedItem();
            viewModel.deleteConversion(selected);
        });

        view.codeField.textProperty().bindBidirectional(viewModel.codeProperty());
        view.nameField.textProperty().bindBidirectional(viewModel.nameProperty());
        view.activeCheck.selectedProperty().bindBidirectional(viewModel.activeProperty());
        view.fromCombo.setItems(viewModel.items());
        view.toCombo.setItems(viewModel.items());
        view.fromCombo.valueProperty().bindBidirectional(viewModel.fromUnitProperty());
        view.toCombo.valueProperty().bindBidirectional(viewModel.toUnitProperty());
        view.factorField.textProperty().bindBidirectional(viewModel.factorProperty());

        view.screen.statusLabel.textProperty().bind(viewModel.statusProperty());
        view.screen.errorLabel.textProperty().bind(viewModel.errorProperty());
        view.screen.errorLabel.visibleProperty().bind(Bindings.isNotEmpty(viewModel.errorProperty()));
        view.screen.errorLabel.managedProperty().bind(view.screen.errorLabel.visibleProperty());

        view.form.disableProperty().bind(viewModel.canManageProperty().not());
        view.screen.saveButton.disableProperty().bind(viewModel.canManageProperty().not());
        view.screen.newButton.disableProperty().bind(viewModel.canManageProperty().not());
        view.screen.deleteButton.disableProperty().bind(
                viewModel.canManageProperty().not().or(viewModel.selectedProperty().isNull()));
        view.saveConversionButton.disableProperty().bind(viewModel.canManageProperty().not());
        view.deleteConversionButton.disableProperty().bind(
                viewModel.canManageProperty().not()
                        .or(view.conversionTable.getSelectionModel().selectedItemProperty().isNull()));

        viewModel.newItem();
    }

    private Unit findUnit(long id) {
        return viewModel.items().stream().filter(unit -> unit.id() == id).findFirst().orElse(null);
    }
}
