package com.umkm.smartpos.presentation.master.supplier;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Supplier;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.MasterScreen;
import com.umkm.smartpos.presentation.common.TableColumns;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Tampilan CRUD supplier. */
public final class SupplierView {

    private final SupplierViewModel viewModel;
    final MasterScreen screen;
    final TableView<Supplier> table = new TableView<>();
    final TextField codeField = new TextField();
    final TextField nameField = new TextField();
    final TextField contactField = new TextField();
    final TextField phoneField = new TextField();
    final TextField emailField = new TextField();
    final TextField termField = new TextField();
    final TextField addressField = new TextField();
    final TextArea notesArea = new TextArea();
    final CheckBox activeCheck = new CheckBox("Aktif");
    final VBox form = new VBox(8);

    public SupplierView(AppContext context) {
        this.viewModel = new SupplierViewModel(context);
        this.screen = new MasterScreen("Supplier", table, form);
        build();
        new SupplierController(viewModel, this).bind();
    }

    private void build() {
        table.getColumns().addAll(
                TableColumns.column("Kode", Supplier::code),
                TableColumns.column("Nama", Supplier::name),
                TableColumns.column("Kontak", Supplier::contactName),
                TableColumns.column("Telepon", Supplier::phone),
                TableColumns.column("Term", Supplier::paymentTermDays),
                TableColumns.column("Status", supplier -> supplier.active() ? "Aktif" : "Nonaktif"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(420);

        codeField.getStyleClass().add("appTextField");
        nameField.getStyleClass().add("appTextField");
        contactField.getStyleClass().add("appTextField");
        phoneField.getStyleClass().add("appTextField");
        emailField.getStyleClass().add("appTextField");
        termField.getStyleClass().add("appTextField");
        addressField.getStyleClass().add("appTextField");
        notesArea.setPrefRowCount(3);
        notesArea.getStyleClass().add("appTextField");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("master-form-grid");
        grid.setHgap(14);
        grid.setVgap(4);
        Forms.add(grid, 0, 0, "Kode", codeField);
        Forms.add(grid, 1, 0, "Nama supplier", nameField);
        Forms.add(grid, 0, 1, "Kontak", contactField);
        Forms.add(grid, 1, 1, "Telepon", phoneField);
        Forms.add(grid, 0, 2, "Email", emailField);
        Forms.add(grid, 1, 2, "Term pembayaran (hari)", termField);
        Forms.add(grid, 0, 3, "Alamat", addressField);
        Forms.add(grid, 1, 3, "Catatan", notesArea);
        grid.add(activeCheck, 0, 4, 2, 1);

        form.getStyleClass().add("master-form");
        form.setPadding(new Insets(12));
        form.getChildren().add(grid);
    }

    public Parent root() {
        return screen.root();
    }

    public MasterScreen screen() {
        return screen;
    }

    public SupplierViewModel viewModel() {
        return viewModel;
    }
}
