package com.umkm.smartpos.presentation.master.customer;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.business.master.CustomerService;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.Customer;
import com.umkm.smartpos.util.DateTimeUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;

/** State dan aksi layar pelanggan. */
public final class CustomerViewModel {

    private final AppContext context;
    private final CustomerService service;
    private final ObservableList<Customer> items = FXCollections.observableArrayList();

    private final StringProperty search = new SimpleStringProperty();
    private final StringProperty code = new SimpleStringProperty();
    private final StringProperty name = new SimpleStringProperty();
    private final StringProperty phone = new SimpleStringProperty();
    private final StringProperty email = new SimpleStringProperty();
    private final StringProperty address = new SimpleStringProperty();
    private final StringProperty customerType = new SimpleStringProperty("umum");
    private final StringProperty classification = new SimpleStringProperty();
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final ObjectProperty<LocalDate> joinedAt = new SimpleObjectProperty<>(LocalDate.now());
    private final ObjectProperty<Customer> selected = new SimpleObjectProperty<>();
    private final BooleanProperty active = new SimpleBooleanProperty(true);
    private final BooleanProperty canManage = new SimpleBooleanProperty(false);

    public CustomerViewModel(AppContext context) {
        this.context = context;
        this.service = context.customers();
        this.canManage.set(context.permissions().has(context.session().user(), PermissionCode.CUSTOMER_MANAGE));
        refresh();
    }

    public void refresh() {
        error.set("");
        try {
            items.setAll(service.list(context.session().user()));
            status.set(items.size() + " pelanggan ditemukan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal memuat pelanggan."));
        }
    }

    public void select(Customer customer) {
        selected.set(customer);
        if (customer == null) {
            clearForm();
            return;
        }
        code.set(customer.code() == null ? "" : customer.code());
        name.set(customer.name());
        phone.set(customer.phone() == null ? "" : customer.phone());
        email.set(customer.email() == null ? "" : customer.email());
        address.set(customer.address() == null ? "" : customer.address());
        customerType.set(customer.customerType() == null ? "umum" : customer.customerType());
        classification.set(customer.classification() == null ? "" : customer.classification());
        var parsed = DateTimeUtil.parseIso(customer.joinedAt());
        joinedAt.set(parsed == null ? LocalDate.now() : parsed.toLocalDate());
        active.set(customer.active());
        status.set("Mengubah pelanggan: " + customer.name());
    }

    public void newItem() {
        selected.set(null);
        clearForm();
        status.set("Pelanggan baru.");
    }

    public void save() {
        error.set("");
        try {
            LocalDate joined = joinedAt.get() == null ? LocalDate.now() : joinedAt.get();
            Customer customer = new Customer(
                    selected.get() == null ? 0 : selected.get().id(),
                    1, code.get(), name.get(), phone.get(), email.get(), address.get(),
                    DateTimeUtil.iso(joined.atStartOfDay()),
                    customerType.get(), classification.get(), active.get(),
                    selected.get() == null ? "" : selected.get().createdAt(),
                    selected.get() == null ? "" : selected.get().updatedAt());
            Customer saved = service.save(context.session().user(), customer);
            refresh();
            select(saved);
            status.set("Pelanggan '" + saved.name() + "' disimpan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menyimpan pelanggan."));
        }
    }

    public void archive() {
        Customer customer = selected.get();
        if (customer == null || customer.id() == 0) {
            error.set("Pilih pelanggan yang akan diarsipkan.");
            return;
        }
        error.set("");
        try {
            service.archive(context.session().user(), customer.id());
            newItem();
            refresh();
            status.set("Pelanggan '" + customer.name() + "' diarsipkan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal mengarsipkan pelanggan."));
        }
    }

    private void clearForm() {
        code.set("");
        name.set("");
        phone.set("");
        email.set("");
        address.set("");
        customerType.set("umum");
        classification.set("");
        joinedAt.set(LocalDate.now());
        active.set(true);
    }

    private String message(RuntimeException e, String fallback) {
        return e.getMessage() == null || e.getMessage().isBlank() ? fallback : e.getMessage();
    }

    public ObservableList<Customer> items() {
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

    public StringProperty phoneProperty() {
        return phone;
    }

    public StringProperty emailProperty() {
        return email;
    }

    public StringProperty addressProperty() {
        return address;
    }

    public StringProperty customerTypeProperty() {
        return customerType;
    }

    public StringProperty classificationProperty() {
        return classification;
    }

    public ObjectProperty<LocalDate> joinedAtProperty() {
        return joinedAt;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public ObjectProperty<Customer> selectedProperty() {
        return selected;
    }

    public BooleanProperty activeProperty() {
        return active;
    }

    public BooleanProperty canManageProperty() {
        return canManage;
    }
}
