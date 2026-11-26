package com.umkm.smartpos.presentation.master;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.presentation.master.category.CategoryView;
import com.umkm.smartpos.presentation.master.product.ProductView;
import com.umkm.smartpos.presentation.master.supplier.SupplierView;
import com.umkm.smartpos.presentation.master.unit.UnitView;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;

/** Modul master data dengan tab yang mengikuti hak akses pengguna. */
public final class MasterDataView {

    private final TabPane root = new TabPane();

    public MasterDataView(AppContext context) {
        root.getStyleClass().add("master-tabs");
        root.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        AuthenticatedUser user = context.session().user();
        boolean canProduct = context.permissions().has(user, PermissionCode.PRODUCT_VIEW);
        boolean canCategory = canProduct || context.permissions().has(user, PermissionCode.CATEGORY_MANAGE);
        boolean canSupplier = context.permissions().has(user, PermissionCode.SUPPLIER_MANAGE);

        if (canProduct) {
            root.getTabs().add(tab("Produk", new ProductView(context).root()));
        }
        if (canCategory) {
            root.getTabs().add(tab("Kategori", new CategoryView(context).root()));
            root.getTabs().add(tab("Satuan", new UnitView(context).root()));
        }
        if (canSupplier) {
            root.getTabs().add(tab("Supplier", new SupplierView(context).root()));
        }
        if (root.getTabs().isEmpty()) {
            root.getTabs().add(tab("Master Data", new Label("Tidak ada master data yang dapat diakses.")));
        }
    }

    private Tab tab(String title, Parent content) {
        Tab tab = new Tab(title, content);
        tab.setClosable(false);
        return tab;
    }

    public Parent root() {
        return root;
    }
}
