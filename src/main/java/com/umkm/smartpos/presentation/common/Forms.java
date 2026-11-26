package com.umkm.smartpos.presentation.common;

import javafx.geometry.Insets;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Helper pembentuk form agar tampilan antar modul master data konsisten. */
public final class Forms {

    private Forms() {
    }

    public static VBox field(String labelText, Control control) {
        Label label = new Label(labelText);
        label.getStyleClass().add("field-label");
        VBox box = new VBox(5, label, control);
        box.setPadding(new Insets(0, 0, 6, 0));
        VBox.setVgrow(control, Priority.NEVER);
        return box;
    }

    public static void add(GridPane grid, int column, int row, String labelText, Control control) {
        grid.add(field(labelText, control), column, row);
    }

    public static Label statusLabel() {
        Label label = new Label();
        label.getStyleClass().add("master-status");
        label.setWrapText(true);
        label.setMinHeight(18);
        return label;
    }

    public static Label errorLabel() {
        Label label = new Label();
        label.getStyleClass().add("master-error");
        label.setWrapText(true);
        label.setMinHeight(18);
        return label;
    }
}
