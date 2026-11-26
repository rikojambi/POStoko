package com.umkm.smartpos.presentation.inventory;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.OpnameItemInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.PurchaseDetail;
import com.umkm.smartpos.domain.model.PurchaseItem;
import com.umkm.smartpos.domain.model.PurchaseItemInput;
import com.umkm.smartpos.domain.model.Sale;
import com.umkm.smartpos.domain.model.SaleItem;
import com.umkm.smartpos.domain.model.SaleReturn;
import com.umkm.smartpos.domain.model.SaleReturnItemInput;
import com.umkm.smartpos.domain.model.StockBalanceRow;
import com.umkm.smartpos.domain.model.StockMovement;
import com.umkm.smartpos.domain.model.StockOpname;
import com.umkm.smartpos.domain.model.StockOpnameItem;
import com.umkm.smartpos.domain.model.Supplier;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.util.ArrayList;
import java.util.List;

/** State layar inventori: stok, pembelian, opname, dan retur. */
public final class InventoryViewModel {

    private final AppContext context;
    private final AuthenticatedUser user;

    private final ObservableList<StockBalanceRow> stockRows = FXCollections.observableArrayList();
    private final ObservableList<StockMovement> movements = FXCollections.observableArrayList();
    private final ObservableList<PurchaseDetail> purchases = FXCollections.observableArrayList();
    private final ObservableList<PurchaseItem> purchaseItems = FXCollections.observableArrayList();
    private final ObservableList<StockOpname> opnames = FXCollections.observableArrayList();
    private final ObservableList<StockOpnameItem> opnameItems = FXCollections.observableArrayList();
    private final ObservableList<SaleReturn> returns = FXCollections.observableArrayList();
    private final ObservableList<Product> products = FXCollections.observableArrayList();
    private final ObservableList<Supplier> suppliers = FXCollections.observableArrayList();
    private final ObservableList<Sale> sales = FXCollections.observableArrayList();
    private final ObservableList<SaleItem> saleItems = FXCollections.observableArrayList();
    private final ObservableList<OpnameItemInput> draftOpname = FXCollections.observableArrayList();

    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final BooleanProperty canStockView = new SimpleBooleanProperty();
    private final BooleanProperty canStockEdit = new SimpleBooleanProperty();
    private final BooleanProperty canOpname = new SimpleBooleanProperty();
    private final BooleanProperty canPurchaseView = new SimpleBooleanProperty();
    private final BooleanProperty canPurchaseEdit = new SimpleBooleanProperty();
    private final BooleanProperty canReturnView = new SimpleBooleanProperty();
    private final BooleanProperty canReturnCreate = new SimpleBooleanProperty();
    private final BooleanProperty canReturnApprove = new SimpleBooleanProperty();

    public InventoryViewModel(AppContext context) {
        this.context = context;
        this.user = context.session().user();
        canStockView.set(context.permissions().has(user, PermissionCode.STOCK_VIEW));
        canStockEdit.set(context.permissions().has(user, PermissionCode.STOCK_EDIT));
        canOpname.set(context.permissions().has(user, PermissionCode.STOCK_OPNAME));
        canPurchaseView.set(context.permissions().has(user, PermissionCode.PURCHASE_VIEW));
        canPurchaseEdit.set(context.permissions().has(user, PermissionCode.PURCHASE_EDIT));
        canReturnView.set(context.permissions().has(user, PermissionCode.RETURN_VIEW));
        canReturnCreate.set(context.permissions().has(user, PermissionCode.RETURN_CREATE));
        canReturnApprove.set(context.permissions().has(user, PermissionCode.RETURN_APPROVE));
        refresh();
    }

    public void refresh() {
        error.set("");
        refreshStock();
        refreshProducts();
        refreshSuppliers();
        refreshPurchases();
        refreshOpnames();
        refreshReturns();
        refreshSales();
        status.set("Data inventori dimuat ulang");
    }

    public void refreshStock() {
        run(() -> {
            stockRows.setAll(context.inventory().stockReport(user));
            movements.setAll(context.inventory().movements(user, null, 200));
        }, "Gagal memuat stok.");
    }

    public void refreshProducts() {
        run(() -> products.setAll(context.products().list(user, "", false)),
                "Gagal memuat daftar produk.");
    }

    private void refreshSuppliers() {
        run(() -> suppliers.setAll(context.suppliers().list(user)), "Gagal memuat daftar supplier.");
    }

    public void refreshPurchases() {
        run(() -> purchases.setAll(context.purchases().list(user)), "Gagal memuat pembelian.");
    }

    public void refreshOpnames() {
        run(() -> opnames.setAll(context.inventory().opnames(user)), "Gagal memuat opname.");
    }

    public void refreshReturns() {
        run(() -> returns.setAll(context.returns().list(user)), "Gagal memuat retur.");
    }

    private void refreshSales() {
        run(() -> sales.setAll(context.sales().history(user, "").stream()
                .map(detail -> detail.sale()).toList()), "Gagal memuat daftar transaksi.");
    }

    public void filterMovements(Long productId) {
        run(() -> movements.setAll(context.inventory().movements(user, productId, 200)),
                "Gagal memuat pergerakan stok.");
    }

    public void selectPurchase(PurchaseDetail detail) {
        purchaseItems.setAll(detail == null ? List.of() : detail.items());
    }

    public void selectOpname(long opnameId) {
        run(() -> opnameItems.setAll(context.inventory().opnameItems(user, opnameId)),
                "Gagal memuat baris opname.");
    }

    public void selectSale(long saleId) {
        run(() -> saleItems.setAll(context.sales().find(user, saleId).items()),
                "Gagal memuat barang transaksi.");
    }

    public void adjust(long productId, Long variantId, long quantity, String reason) {
        run(() -> {
            context.inventory().adjust(user, new com.umkm.smartpos.domain.model.StockAdjustment(
                    productId, variantId, quantity, reason));
            refreshStock();
            status.set("Stok berhasil disesuaikan");
        }, "Gagal menyesuaikan stok.");
    }

    public void createPurchase(long supplierId, long productId, long quantity, long unitCost,
                               long discount, long tax, String notes) {
        run(() -> {
            PurchaseItemInput item = new PurchaseItemInput(productId, null, quantity, unitCost,
                    discount, tax, null, null);
            PurchaseDetail detail = context.purchases().create(user, supplierId, List.of(item),
                    0, 0, 0, notes);
            refreshPurchases();
            status.set("Pesanan pembelian " + detail.purchase().purchaseNo() + " tersimpan");
        }, "Gagal menyimpan pembelian.");
    }

    public void receivePurchase(long purchaseId, long itemId, long quantity) {
        run(() -> {
            PurchaseDetail detail = context.purchases().receive(user, purchaseId,
                    java.util.Map.of(itemId, quantity));
            refreshPurchases();
            refreshStock();
            selectPurchase(detail);
            status.set("Barang pembelian " + detail.purchase().purchaseNo() + " diterima");
        }, "Gagal menerima barang pembelian.");
    }

    public void addDraftOpname(long productId, long actualQuantity, String notes) {
        run(() -> {
            Product product = products.stream().filter(value -> value.id() == productId)
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("Produk belum dipilih."));
            long system = stockRows.stream()
                    .filter(row -> row.productId() == productId && row.variantId() == null)
                    .mapToLong(StockBalanceRow::quantity).sum();
            draftOpname.add(new OpnameItemInput(productId, null, actualQuantity, notes));
            status.set(product.name() + ": sistem " + system + ", fisik " + actualQuantity
                    + " (selisih " + (actualQuantity - system) + ")");
        }, "Gagal menambah baris opname.");
    }

    public void clearDraftOpname() {
        draftOpname.clear();
        status.set("Baris opname dikosongkan");
    }

    public void saveOpname(String notes) {
        run(() -> {
            long id = context.inventory().createOpname(user, new ArrayList<>(draftOpname), notes);
            draftOpname.clear();
            refreshOpnames();
            selectOpname(id);
            status.set("Opname tersimpan dengan nomor yang dibuat sistem");
        }, "Gagal menyimpan opname.");
    }

    public void completeOpname(long opnameId) {
        run(() -> {
            context.inventory().completeOpname(user, opnameId);
            refreshOpnames();
            refreshStock();
            selectOpname(opnameId);
            status.set("Opname selesai dan selisih stok dicatat");
        }, "Gagal menyelesaikan opname.");
    }

    public void requestReturn(long saleId, long saleItemId, long quantity, String condition,
                              String reason) {
        run(() -> {
            long id = context.returns().request(user, saleId,
                    List.of(new SaleReturnItemInput(saleItemId, quantity, condition)), reason);
            refreshReturns();
            status.set("Retur " + id + " diajukan dan menunggu persetujuan");
        }, "Gagal mengajukan retur.");
    }

    public void approveReturn(long returnId) {
        run(() -> {
            context.returns().approve(user, returnId);
            refreshReturns();
            refreshStock();
            status.set("Retur disetujui dan stok dikembalikan");
        }, "Gagal menyetujui retur.");
    }

    public ObservableList<StockBalanceRow> stockRows() {
        return stockRows;
    }

    public ObservableList<StockMovement> movements() {
        return movements;
    }

    public ObservableList<PurchaseDetail> purchases() {
        return purchases;
    }

    public ObservableList<PurchaseItem> purchaseItems() {
        return purchaseItems;
    }

    public ObservableList<StockOpname> opnames() {
        return opnames;
    }

    public ObservableList<StockOpnameItem> opnameItems() {
        return opnameItems;
    }

    public ObservableList<SaleReturn> returns() {
        return returns;
    }

    public ObservableList<Product> products() {
        return products;
    }

    public ObservableList<Supplier> suppliers() {
        return suppliers;
    }

    public ObservableList<Sale> sales() {
        return sales;
    }

    public ObservableList<SaleItem> saleItems() {
        return saleItems;
    }

    public ObservableList<OpnameItemInput> draftOpname() {
        return draftOpname;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public BooleanProperty canStockViewProperty() {
        return canStockView;
    }

    public BooleanProperty canStockEditProperty() {
        return canStockEdit;
    }

    public BooleanProperty canOpnameProperty() {
        return canOpname;
    }

    public BooleanProperty canPurchaseViewProperty() {
        return canPurchaseView;
    }

    public BooleanProperty canPurchaseEditProperty() {
        return canPurchaseEdit;
    }

    public BooleanProperty canReturnViewProperty() {
        return canReturnView;
    }

    public BooleanProperty canReturnCreateProperty() {
        return canReturnCreate;
    }

    public BooleanProperty canReturnApproveProperty() {
        return canReturnApprove;
    }

    private void run(Runnable action, String fallbackMessage) {
        try {
            action.run();
        } catch (RuntimeException e) {
            String message = e.getMessage();
            error.set(message == null || message.isBlank() ? fallbackMessage : message);
        }
    }
}
