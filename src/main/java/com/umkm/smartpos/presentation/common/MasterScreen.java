package com.umkm.smartpos.presentation.common;

import com.umkm.smartpos.presentation.common.Forms;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Kerangka umum layar master data: toolbar, tabel, form, dan status. */
public final class MasterScreen {

    private final BorderPane root = new BorderPane();
    public final Label title = new Label();
    public final TextField searchField = new TextField();
    public final Button refreshButton = new Button("Muat ulang");
    public final Button newButton = new Button("Baru");
    public final Button saveButton = new Button("Simpan");
    public final Button deleteButton = new Button("Arsipkan");
    public final Label statusLabel = Forms.statusLabel();
    public final Label errorLabel = Forms.errorLabel();

    public <T> MasterScreen(String titleText, TableView<T> table, Node form) {
        title.setText(titleText);
        title.getStyleClass().add("page-title");
        root.getStyleClass().add("master-screen");

        searchField.setPromptText("Cari nama, kode, atau SKU");
        searchField.getStyleClass().add("appTextField");
        searchField.setPrefWidth(260);
        refreshButton.getStyleClass().add("secondaryButton");
        newButton.getStyleClass().add("secondaryButton");
        saveButton.getStyleClass().add("primaryButton");
        deleteButton.getStyleClass().add("secondaryButton");
        deleteButton.setTooltip(new Tooltip("Data diarsipkan, bukan dihapus permanen"));

        HBox toolbar = new HBox(10, title, spacer(), searchField, refreshButton,
                newButton, saveButton, deleteButton);
        toolbar.getStyleClass().add("master-toolbar");
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(18, 20, 12, 20));

        table.setPlaceholder(new Label("Belum ada data. Klik 'Baru' untuk menambah."));
        VBox.setVgrow(table, Priority.ALWAYS);
        HBox.setHgrow(table, Priority.ALWAYS);

        VBox tablePane = new VBox(8, table);
        tablePane.getStyleClass().add("master-table-pane");
        tablePane.setPadding(new Insets(0, 4, 12, 20));

        ScrollPane formScroll = new ScrollPane(form);
        formScroll.getStyleClass().add("master-form-scroll");
        formScroll.setFitToWidth(true);
        formScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox formPane = new VBox(8, formScroll);
        formPane.getStyleClass().add("master-form-pane");
        formPane.setPadding(new Insets(0, 20, 12, 4));

        SplitPane split = new SplitPane(tablePane, formPane);
        split.setDividerPositions(0.56);
        VBox.setVgrow(split, Priority.ALWAYS);
        HBox.setHgrow(split, Priority.ALWAYS);

        HBox statusBar = new HBox(16, statusLabel, errorLabel);
        statusBar.getStyleClass().add("master-status-bar");
        statusBar.setPadding(new Insets(6, 20, 14, 20));
        HBox.setHgrow(statusLabel, Priority.ALWAYS);

        VBox center = new VBox(split, statusBar);
        VBox.setVgrow(split, Priority.ALWAYS);

        root.setTop(toolbar);
        root.setCenter(center);
        return;
    }

    public BorderPane root() {
        return root;
    }

    private Node spacer() {
        javafx.scene.layout.Region spacer = new javafx.scene.layout.Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }
}
