package com.umkm.smartpos.presentation.master.category;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.business.master.CategoryService;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.Category;
import com.umkm.smartpos.util.ValidationUtil;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

/** State dan aksi layar kategori. */
public final class CategoryViewModel {

    private final AppContext context;
    private final CategoryService service;
    private final ObservableList<Category> items = FXCollections.observableArrayList();
    private final ObservableList<Category> parentOptions = FXCollections.observableArrayList();

    private final StringProperty search = new SimpleStringProperty();
    private final StringProperty code = new SimpleStringProperty();
    private final StringProperty name = new SimpleStringProperty();
    private final StringProperty icon = new SimpleStringProperty();
    private final StringProperty sortOrder = new SimpleStringProperty("0");
    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final ObjectProperty<Category> parent = new SimpleObjectProperty<>();
    private final ObjectProperty<Category> selected = new SimpleObjectProperty<>();
    private final BooleanProperty active = new SimpleBooleanProperty(true);
    private final BooleanProperty canManage = new SimpleBooleanProperty(false);

    public CategoryViewModel(AppContext context) {
        this.context = context;
        this.service = context.categories();
        this.canManage.set(context.permissions().has(context.session().user(), PermissionCode.CATEGORY_MANAGE));
        refresh();
    }

    public void refresh() {
        error.set("");
        try {
            items.setAll(service.list(context.session().user()));
            parentOptions.clear();
            parentOptions.add(null);
            parentOptions.addAll(items);
            status.set(items.size() + " kategori ditemukan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal memuat kategori."));
        }
    }

    public void select(Category category) {
        selected.set(category);
        if (category == null) {
            clearForm();
            return;
        }
        code.set(category.code() == null ? "" : category.code());
        name.set(category.name());
        icon.set(category.icon() == null ? "" : category.icon());
        sortOrder.set(String.valueOf(category.sortOrder()));
        active.set(category.active());
        parent.set(findParent(category.parentId()));
        status.set("Mengubah kategori: " + category.name());
    }

    public void newItem() {
        selected.set(null);
        clearForm();
        sortOrder.set(String.valueOf(items.size() + 1));
        status.set("Kategori baru.");
    }

    public void save() {
        error.set("");
        try {
            Category saved = service.save(context.session().user(), current());
            refresh();
            select(saved);
            status.set("Kategori '" + saved.name() + "' disimpan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal menyimpan kategori."));
        }
    }

    public void archive() {
        Category category = selected.get();
        if (category == null || category.id() == 0) {
            error.set("Pilih kategori yang akan diarsipkan.");
            return;
        }
        error.set("");
        try {
            service.archive(context.session().user(), category.id());
            newItem();
            refresh();
            status.set("Kategori '" + category.name() + "' diarsipkan.");
        } catch (RuntimeException e) {
            error.set(message(e, "Gagal mengarsipkan kategori."));
        }
    }

    private Category current() {
        long id = selected.get() == null ? 0 : selected.get().id();
        Category chosenParent = parent.get();
        String createdAt = selected.get() == null ? "" : selected.get().createdAt();
        return new Category(
                id, 1, chosenParent == null ? null : chosenParent.id(),
                code.get(), name.get(), icon.get(),
                ValidationUtil.parseInt(sortOrder.get(), "Urutan"),
                active.get(), createdAt, createdAt);
    }

    private Category findParent(Long parentId) {
        if (parentId == null) {
            return null;
        }
        return items.stream().filter(item -> item.id() == parentId).findFirst().orElse(null);
    }

    private void clearForm() {
        code.set("");
        name.set("");
        icon.set("");
        sortOrder.set("0");
        active.set(true);
        parent.set(null);
    }

    private String message(RuntimeException e, String fallback) {
        return e.getMessage() == null || e.getMessage().isBlank() ? fallback : e.getMessage();
    }

    public ObservableList<Category> items() {
        return items;
    }

    public ObservableList<Category> parentOptions() {
        return parentOptions;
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

    public StringProperty iconProperty() {
        return icon;
    }

    public StringProperty sortOrderProperty() {
        return sortOrder;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public ObjectProperty<Category> parentProperty() {
        return parent;
    }

    public ObjectProperty<Category> selectedProperty() {
        return selected;
    }

    public BooleanProperty activeProperty() {
        return active;
    }

    public BooleanProperty canManageProperty() {
        return canManage;
    }
}
