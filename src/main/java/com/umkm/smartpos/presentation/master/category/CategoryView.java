package com.umkm.smartpos.presentation.master.category;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.Category;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.MasterScreen;
import com.umkm.smartpos.presentation.common.TableColumns;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/** Tampilan CRUD kategori produk. */
public final class CategoryView {

    private final CategoryViewModel viewModel;
    final MasterScreen screen;
    final TableView<Category> table = new TableView<>();
    final TextField codeField = new TextField();
    final TextField nameField = new TextField();
    final ComboBox<Category> parentCombo = new ComboBox<>();
    final TextField iconField = new TextField();
    final TextField sortField = new TextField();
    final CheckBox activeCheck = new CheckBox("Aktif");
    final VBox form = new VBox(8);

    public CategoryView(AppContext context) {
        this.viewModel = new CategoryViewModel(context);
        this.screen = new MasterScreen("Kategori Produk", table, form);
        build();
        new CategoryController(viewModel, this).bind();
    }

    private void build() {
        table.getColumns().addAll(
                TableColumns.column("Kode", Category::code),
                TableColumns.column("Nama", Category::name),
                TableColumns.column("Induk", category -> category.parentId() == null ? "—" : "ID " + category.parentId()),
                TableColumns.column("Urutan", Category::sortOrder),
                TableColumns.column("Status", category -> category.active() ? "Aktif" : "Nonaktif"));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPrefHeight(420);

        codeField.getStyleClass().add("appTextField");
        nameField.getStyleClass().add("appTextField");
        iconField.getStyleClass().add("appTextField");
        sortField.getStyleClass().add("appTextField");
        parentCombo.getStyleClass().add("appChoiceBox");
        parentCombo.setMaxWidth(Double.MAX_VALUE);
        parentCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Category category) {
                return category == null ? "— Kategori root —" : category.name();
            }

            @Override
            public Category fromString(String string) {
                return null;
            }
        });

        GridPane grid = new GridPane();
        grid.getStyleClass().add("master-form-grid");
        grid.setHgap(14);
        grid.setVgap(4);
        Forms.add(grid, 0, 0, "Kode", codeField);
        Forms.add(grid, 1, 0, "Nama kategori", nameField);
        Forms.add(grid, 0, 1, "Induk", parentCombo);
        Forms.add(grid, 1, 1, "Ikon (opsional)", iconField);
        Forms.add(grid, 0, 2, "Urutan", sortField);
        grid.add(activeCheck, 0, 3, 2, 1);

        form.getStyleClass().add("master-form");
        form.setPadding(new Insets(12));
        form.getChildren().addAll(grid);
    }

    public Parent root() {
        return screen.root();
    }

    public MasterScreen screen() {
        return screen;
    }

    public CategoryViewModel viewModel() {
        return viewModel;
    }
}
