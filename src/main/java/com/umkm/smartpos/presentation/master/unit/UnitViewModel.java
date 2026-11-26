package com.umkm.smartpos.presentation.master.unit;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.business.master.UnitService;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.domain.model.UnitConversion;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** State dan aksi layar satuan serta konversinya. */
public final class UnitViewModel {

    private final AppContext context;
    private final UnitService service;
    private final ObservableList<Unit> items = FXCollections.observableArrayList();
    private final ObservableList<UnitConversion> conversions = FXCollections.observableArrayList();

    private final StringProperty code = new SimpleStringProperty();
    private final StringProperty name = new SimpleStringProperty();
    private final StringProperty factor = new SimpleStringProperty("1");
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final ObjectProperty<Unit> selected = new SimpleObjectProperty<>();
    private final ObjectProperty<Unit> fromUnit = new SimpleObjectProperty<>();
    private final ObjectProperty<Unit> toUnit = new SimpleObjectProperty<>();
    private final BooleanProperty active = new SimpleBooleanProperty(true);
    private final BooleanProperty canManage = new SimpleBooleanProperty(false);

    public UnitViewModel(AppContext context) {
        this.context = context;
        this.service = context.units();
        this.canManage.set(context.permissions().has(context.session().user(), PermissionCode.CATEGORY_MANAGE));
        refresh();
    }

    public void refresh() {
        error.set("");
        try {
            items.setAll(service.list(context.session().user()));
            conversions.setAll(service.conversions(context.session().user()));
            status.set(items.size() + " satuan, " + conversions.size() + " konversi.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal memuat satuan."));
        }
    }

    public void select(Unit unit) {
        selected.set(unit);
        if (unit == null) {
            clearForm();
            return;
        }
        code.set(unit.code());
        name.set(unit.name());
        active.set(unit.active());
        status.set("Mengubah satuan: " + unit.code());
    }

    public void newItem() {
        selected.set(null);
        clearForm();
        status.set("Satuan baru.");
    }

    public void save() {
        error.set("");
        try {
            Unit unit = new Unit(
                    selected.get() == null ? 0 : selected.get().id(),
                    code.get(), name.get(), active.get(),
                    selected.get() == null ? "" : selected.get().createdAt());
            Unit saved = service.save(context.session().user(), unit);
            refresh();
            select(saved);
            status.set("Satuan '" + saved.code() + "' disimpan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menyimpan satuan."));
        }
    }

    public void deactivate() {
        Unit unit = selected.get();
        if (unit == null || unit.id() == 0) {
            error.set("Pilih satuan yang akan dinonaktifkan.");
            return;
        }
        error.set("");
        try {
            service.deactivate(context.session().user(), unit.id());
            newItem();
            refresh();
            status.set("Satuan '" + unit.code() + "' dinonaktifkan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menonaktifkan satuan."));
        }
    }

    public void saveConversion() {
        error.set("");
        Unit from = fromUnit.get();
        Unit to = toUnit.get();
        if (from == null || to == null) {
            error.set("Pilih satuan asal dan tujuan.");
            return;
        }
        try {
            double parsed = ValidationUtil.parseDouble(factor.get(), "Faktor konversi");
            service.saveConversion(context.session().user(), from.id(), to.id(), parsed);
            refresh();
            status.set("Konversi " + from.code() + " → " + to.code() + " disimpan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menyimpan konversi."));
        }
    }

    public void deleteConversion(UnitConversion conversion) {
        if (conversion == null) {
            error.set("Pilih konversi yang akan dihapus.");
            return;
        }
        error.set("");
        try {
            service.deleteConversion(context.session().user(), conversion.id());
            refresh();
            status.set("Konversi dihapus.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menghapus konversi."));
        }
    }

    private void clearForm() {
        code.set("");
        name.set("");
        active.set(true);
    }

    private String message(RuntimeException e, String fallback) {
        return e.getMessage() == null || e.getMessage().isBlank() ? fallback : e.getMessage();
    }

    public ObservableList<Unit> items() {
        return items;
    }

    public ObservableList<UnitConversion> conversions() {
        return conversions;
    }

    public StringProperty codeProperty() {
        return code;
    }

    public StringProperty nameProperty() {
        return name;
    }

    public StringProperty factorProperty() {
        return factor;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public ObjectProperty<Unit> selectedProperty() {
        return selected;
    }

    public ObjectProperty<Unit> fromUnitProperty() {
        return fromUnit;
    }

    public ObjectProperty<Unit> toUnitProperty() {
        return toUnit;
    }

    public BooleanProperty activeProperty() {
        return active;
    }

    public BooleanProperty canManageProperty() {
        return canManage;
    }
}
