package com.umkm.smartpos.presentation.common;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.scene.control.TableColumn;

import java.util.function.Function;

/** Helper pembuat kolom tabel untuk model record (tanpa getter JavaBean). */
public final class TableColumns {

    private TableColumns() {
    }

    public static <T, S> TableColumn<T, S> column(String title, Function<T, S> extractor) {
        TableColumn<T, S> column = new TableColumn<>(title);
        column.setCellValueFactory(data ->
                new ReadOnlyObjectWrapper<>(extractor.apply(data.getValue())));
        return column;
    }
}
