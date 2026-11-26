package com.umkm.smartpos.presentation.master.supplier;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.business.master.SupplierService;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.Supplier;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** State dan aksi layar supplier. */
public final class SupplierViewModel {

    private final AppContext context;
    private final SupplierService service;
    private final ObservableList<Supplier> items = FXCollections.observableArrayList();

    private final StringProperty search = new SimpleStringProperty();
    private final StringProperty code = new SimpleStringProperty();
    private final StringProperty name = new SimpleStringProperty();
    private final StringProperty address = new SimpleStringProperty();
    private final StringProperty contactName = new SimpleStringProperty();
    private final StringProperty phone = new SimpleStringProperty();
    private final StringProperty email = new SimpleStringProperty();
    private final StringProperty paymentTerm = new SimpleStringProperty("0");
    private final StringProperty notes = new SimpleStringProperty();
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final ObjectProperty<Supplier> selected = new SimpleObjectProperty<>();
    private final BooleanProperty active = new SimpleBooleanProperty(true);
    private final BooleanProperty canManage = new SimpleBooleanProperty(false);

    public SupplierViewModel(AppContext context) {
        this.context = context;
        this.service = context.suppliers();
        this.canManage.set(context.permissions().has(context.session().user(), PermissionCode.SUPPLIER_MANAGE));
        refresh();
    }

    public void refresh() {
        error.set("");
        try {
            items.setAll(service.list(context.session().user()));
            status.set(items.size() + " supplier ditemukan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal memuat supplier."));
        }
    }

    public void select(Supplier supplier) {
        selected.set(supplier);
        if (supplier == null) {
            clearForm();
            return;
        }
        code.set(supplier.code() == null ? "" : supplier.code());
        name.set(supplier.name());
        address.set(supplier.address() == null ? "" : supplier.address());
        contactName.set(supplier.contactName() == null ? "" : supplier.contactName());
        phone.set(supplier.phone() == null ? "" : supplier.phone());
        email.set(supplier.email() == null ? "" : supplier.email());
        paymentTerm.set(String.valueOf(supplier.paymentTermDays()));
        notes.set(supplier.notes() == null ? "" : supplier.notes());
        active.set(supplier.active());
        status.set("Mengubah supplier: " + supplier.name());
    }

    public void newItem() {
        selected.set(null);
        clearForm();
        status.set("Supplier baru.");
    }

    public void save() {
        error.set("");
        try {
            Supplier supplier = new Supplier(
                    selected.get() == null ? 0 : selected.get().id(),
                    1, code.get(), name.get(), address.get(), contactName.get(),
                    phone.get(), email.get(),
                    ValidationUtil.parseInt(paymentTerm.get(), "Lama pembayaran"),
                    notes.get(), active.get(),
                    selected.get() == null ? "" : selected.get().createdAt(),
                    selected.get() == null ? "" : selected.get().updatedAt());
            Supplier saved = service.save(context.session().user(), supplier);
            refresh();
            select(saved);
            status.set("Supplier '" + saved.name() + "' disimpan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menyimpan supplier."));
        }
    }

    public void archive() {
        Supplier supplier = selected.get();
        if (supplier == null || supplier.id() == 0) {
            error.set("Pilih supplier yang akan diarsipkan.");
            return;
        }
        error.set("");
        try {
            service.archive(context.session().user(), supplier.id());
            newItem();
            refresh();
            status.set("Supplier '" + supplier.name() + "' diarsipkan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal mengarsipkan supplier."));
        }
    }

    private void clearForm() {
        code.set("");
        name.set("");
        address.set("");
        contactName.set("");
        phone.set("");
        email.set("");
        paymentTerm.set("0");
        notes.set("");
        active.set(true);
    }

    private String message(RuntimeException e, String fallback) {
        return e.getMessage() == null || e.getMessage().isBlank() ? fallback : e.getMessage();
    }

    public ObservableList<Supplier> items() {
        return items;
    }

    public StringProperty searchProperty() {
        return search;
    }

    public StringProperty codeProperty() {
        return code;
    }

    public StringProperty nameProperty() {
        return name;
    }

    public StringProperty addressProperty() {
        return address;
    }

    public StringProperty contactNameProperty() {
        return contactName;
    }

    public StringProperty phoneProperty() {
        return phone;
    }

    public StringProperty emailProperty() {
        return email;
    }

    public StringProperty paymentTermProperty() {
        return paymentTerm;
    }

    public StringProperty notesProperty() {
        return notes;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public ObjectProperty<Supplier> selectedProperty() {
        return selected;
    }

    public BooleanProperty activeProperty() {
        return active;
    }

    public BooleanProperty canManageProperty() {
        return canManage;
    }
}
