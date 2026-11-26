package com.umkm.smartpos.presentation.master.customer;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Customer;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.MasterScreen;
import com.umkm.smartpos.presentation.common.TableColumns;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/** Tampilan CRUD data pelanggan. */
public final class CustomerView {

    private final CustomerViewModel viewModel;
    final MasterScreen screen;
    final TableView<Customer> table = new TableView<>();
    final TextField codeField = new TextField();
    final TextField nameField = new TextField();
    final TextField phoneField = new TextField();
    final TextField emailField = new TextField();
    final TextField addressField = new TextField();
    final TextField classificationField = new TextField();
    final DatePicker joinedPicker = new DatePicker();
    final ComboBox<String> typeCombo = new ComboBox<>();
    final CheckBox activeCheck = new CheckBox("Aktif");
    final VBox form = new VBox(8);

    public CustomerView(AppContext context) {
        this.viewModel = new CustomerViewModel(context);
        this.screen = new MasterScreen("Pelanggan", table, form);
        build();
        new CustomerController(viewModel, this).bind();
    }

    private void build() {
        table.getColumns().addAll(
                TableColumns.column("Kode", Customer::code),
                TableColumns.column("Nama", Customer::name),
                TableColumns.column("Telepon", Customer::phone),
                TableColumns.column("Jenis", Customer::customerType),
                TableColumns.column("Klasifikasi", Customer::classification),
                TableColumns.column("Status", customer -> customer.active() ? "Aktif" : "Nonaktif"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(420);

        codeField.getStyleClass().add("appTextField");
        nameField.getStyleClass().add("appTextField");
        phoneField.getStyleClass().add("appTextField");
        emailField.getStyleClass().add("appTextField");
        addressField.getStyleClass().add("appTextField");
        classificationField.getStyleClass().add("appTextField");
        typeCombo.getItems().addAll("umum", "terdaftar", "grosir");
        typeCombo.getStyleClass().add("appChoiceBox");
        typeCombo.setMaxWidth(Double.MAX_VALUE);

        GridPane grid = new GridPane();
        grid.getStyleClass().add("master-form-grid");
        grid.setHgap(14);
        grid.setVgap(4);
        Forms.add(grid, 0, 0, "Kode", codeField);
        Forms.add(grid, 1, 0, "Nama pelanggan", nameField);
        Forms.add(grid, 0, 1, "Telepon", phoneField);
        Forms.add(grid, 1, 1, "Email", emailField);
        Forms.add(grid, 0, 2, "Jenis", typeCombo);
        Forms.add(grid, 1, 2, "Bergabung", joinedPicker);
        Forms.add(grid, 0, 3, "Klasifikasi", classificationField);
        Forms.add(grid, 1, 3, "Alamat", addressField);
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

    public CustomerViewModel viewModel() {
        return viewModel;
    }
}
