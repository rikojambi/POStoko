package com.umkm.smartpos.presentation.master.unit;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.domain.model.UnitConversion;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.MasterScreen;
import com.umkm.smartpos.presentation.common.TableColumns;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Tampilan CRUD satuan dan konversi antar satuan. */
public final class UnitView {

    private final UnitViewModel viewModel;
    final MasterScreen screen;
    final TableView<Unit> table = new TableView<>();
    final TextField codeField = new TextField();
    final TextField nameField = new TextField();
    final CheckBox activeCheck = new CheckBox("Aktif");
    final ComboBox<Unit> fromCombo = new ComboBox<>();
    final ComboBox<Unit> toCombo = new ComboBox<>();
    final TextField factorField = new TextField();
    final Button saveConversionButton = new Button("Simpan konversi");
    final Button deleteConversionButton = new Button("Hapus konversi");
    final TableView<UnitConversion> conversionTable = new TableView<>();
    final VBox form = new VBox(10);

    public UnitView(AppContext context) {
        this.viewModel = new UnitViewModel(context);
        this.screen = new MasterScreen("Satuan & Konversi", table, form);
        build();
        new UnitController(viewModel, this).bind();
    }

    private void build() {
        table.getColumns().addAll(
                TableColumns.column("Kode", Unit::code),
                TableColumns.column("Nama", Unit::name),
                TableColumns.column("Status", unit -> unit.active() ? "Aktif" : "Nonaktif"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(250);

        conversionTable.getColumns().addAll(
                TableColumns.column("Dari", conversion -> unitCode(conversion.fromUnitId())),
                TableColumns.column("Ke", conversion -> unitCode(conversion.toUnitId())),
                TableColumns.column("Faktor", UnitConversion::factor));
        conversionTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        conversionTable.setPrefHeight(140);

        codeField.getStyleClass().add("appTextField");
        nameField.getStyleClass().add("appTextField");
        factorField.getStyleClass().add("appTextField");
        fromCombo.getStyleClass().add("appChoiceBox");
        toCombo.getStyleClass().add("appChoiceBox");
        fromCombo.setMaxWidth(Double.MAX_VALUE);
        toCombo.setMaxWidth(Double.MAX_VALUE);
        StringConverter<Unit> converter = new StringConverter<>() {
            @Override
            public String toString(Unit unit) {
                return unit == null ? "— pilih —" : unit.code() + " — " + unit.name();
            }

            @Override
            public Unit fromString(String string) {
                return null;
            }
        };
        fromCombo.setConverter(converter);
        toCombo.setConverter(converter);
        saveConversionButton.getStyleClass().add("secondaryButton");
        deleteConversionButton.getStyleClass().add("secondaryButton");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("master-form-grid");
        grid.setHgap(14);
        grid.setVgap(4);
        Forms.add(grid, 0, 0, "Kode satuan", codeField);
        Forms.add(grid, 1, 0, "Nama satuan", nameField);
        grid.add(activeCheck, 0, 1, 2, 1);

        GridPane conversionGrid = new GridPane();
        conversionGrid.getStyleClass().add("master-form-grid");
        conversionGrid.setHgap(10);
        conversionGrid.setVgap(4);
        Forms.add(conversionGrid, 0, 0, "Dari satuan", fromCombo);
        Forms.add(conversionGrid, 1, 0, "Ke satuan", toCombo);
        Forms.add(conversionGrid, 0, 1, "Faktor (1 dari = ? ke)", factorField);

        VBox conversionBox = new VBox(8,
                new Label("Konversi satuan"), conversionGrid,
                new javafx.scene.layout.HBox(8, saveConversionButton, deleteConversionButton),
                conversionTable);
        conversionBox.getStyleClass().add("form-section");

        form.getStyleClass().add("master-form");
        form.setPadding(new Insets(12));
        form.getChildren().addAll(grid, conversionBox);
    }

    private String unitCode(long unitId) {
        return viewModel.items().stream()
                .filter(unit -> unit.id() == unitId)
                .map(Unit::code)
                .findFirst()
                .orElse("ID " + unitId);
    }

    public Parent root() {
        return screen.root();
    }

    public MasterScreen screen() {
        return screen;
    }

    public UnitViewModel viewModel() {
        return viewModel;
    }
}
