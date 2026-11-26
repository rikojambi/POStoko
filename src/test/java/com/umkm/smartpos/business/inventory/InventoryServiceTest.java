package com.umkm.smartpos.business.inventory;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.business.master.ProductService;
import com.umkm.smartpos.business.master.SupplierService;
import com.umkm.smartpos.business.pos.SaleService;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.CashRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.CategoryRepository;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.data.repository.InventoryRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.PurchaseRepository;
import com.umkm.smartpos.data.repository.ReturnRepository;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.data.repository.SupplierRepository;
import com.umkm.smartpos.data.repository.UnitRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CartItem;
import com.umkm.smartpos.domain.model.OpnameItemInput;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.PurchaseDetail;
import com.umkm.smartpos.domain.model.PurchaseItemInput;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleItem;
import com.umkm.smartpos.domain.model.SaleRequest;
import com.umkm.smartpos.domain.model.SaleReturnItemInput;
import com.umkm.smartpos.domain.model.Supplier;
import com.umkm.smartpos.domain.model.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian inventori Tahap 4 dengan SQLite nyata. */
class InventoryServiceTest {

    private static final Set<String> SEMUA_PERMISSION = Set.of(
            PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE,
            PermissionCode.SALE_RECEIPT_PRINT, PermissionCode.PRODUCT_VIEW,
            PermissionCode.PRODUCT_CREATE, PermissionCode.SUPPLIER_MANAGE,
            PermissionCode.STOCK_VIEW, PermissionCode.STOCK_EDIT, PermissionCode.STOCK_OPNAME,
            PermissionCode.PURCHASE_VIEW, PermissionCode.PURCHASE_EDIT,
            PermissionCode.RETURN_VIEW, PermissionCode.RETURN_CREATE,
            PermissionCode.RETURN_APPROVE);

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private ProductRepository productRepo;
    private ProductService products;
    private SupplierService suppliers;
    private SaleService sales;
    private PurchaseService purchases;
    private InventoryService inventory;
    private ReturnService returns;
    private AuthenticatedUser owner;
    private long pcsUnitId;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        UserRepository userRepo = new UserRepository(test.database());
        long userId = userRepo.create("owner", "Owner", new BCryptPasswordHasher().hash("owner123"), "owner");
        User user = userRepo.findById(userId).orElseThrow();
        owner = new AuthenticatedUser(user, Set.of("owner"), SEMUA_PERMISSION);

        PermissionService permissions = new PermissionService();
        AuditService audit = new AuditService(new AuditRepository(test.database()));
        CategoryRepository categoryRepo = new CategoryRepository(test.database());
        UnitRepository unitRepo = new UnitRepository(test.database());
        productRepo = new ProductRepository(test.database());
        SupplierRepository supplierRepo = new SupplierRepository(test.database());
        CustomerRepository customerRepo = new CustomerRepository(test.database());
        AppSettingsRepository settings = new AppSettingsRepository(test.database());
        StockRepository stockRepo = new StockRepository(test.database());
        SaleRepository saleRepo = new SaleRepository(test.database());
        Clock clock = Clock.systemDefaultZone();

        products = new ProductService(test.database(), productRepo, categoryRepo, unitRepo,
                permissions, audit, 1L);
        suppliers = new SupplierService(supplierRepo, permissions, audit, 1L);
        sales = new SaleService(test.database(), saleRepo, stockRepo, productRepo, customerRepo,
                settings, permissions, audit, clock, 1L);
        purchases = new PurchaseService(test.database(), new PurchaseRepository(test.database()),
                stockRepo, supplierRepo, productRepo, permissions, audit, clock, 1L);
        inventory = new InventoryService(test.database(), new InventoryRepository(test.database()),
                stockRepo, productRepo, settings, permissions, audit, clock, 1L);
        returns = new ReturnService(test.database(), new ReturnRepository(test.database()),
                saleRepo, stockRepo, settings, new CashRepository(test.database()),
                permissions, audit, clock, 1L);

        pcsUnitId = unitRepo.findAll().stream().filter(unit -> "PCS".equals(unit.code()))
                .findFirst().orElseThrow().id();
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void penerimaanPembelianMenambahStokMelaluiLedgerSecaraBertahap() {
        long supplierId = createSupplier("SUP-INV-1").id();
        Product product = createProduct("INV-BELI-1", 0, 5_000);
        PurchaseDetail purchase = purchases.create(owner, supplierId,
                List.of(new PurchaseItemInput(product.id(), null, 10, 5_000, 0, 0, null, null)),
                0, 0, 0, "Pembelian uji");
        long itemId = purchase.items().get(0).id();

        PurchaseDetail partial = purchases.receive(owner, purchase.purchase().id(),
                java.util.Map.of(itemId, 4L));

        assertEquals("partial", partial.purchase().status());
        assertEquals(4L, partial.items().get(0).quantityReceived());
        assertEquals(4L, stock(product.id()));
        assertEquals(4L, productRepo.findById(product.id()).orElseThrow().stockQuantity());
        assertEquals(1, countMovement("purchase"));

        PurchaseDetail complete = purchases.receive(owner, purchase.purchase().id(),
                java.util.Map.of(itemId, 6L));
        assertEquals("received", complete.purchase().status());
        assertEquals(10L, stock(product.id()));
        assertEquals(2, countMovement("purchase"));
    }

    @Test
    void penerimaanMelebihiPesananDitolakTanpaPerubahanStok() {
        long supplierId = createSupplier("SUP-INV-2").id();
        Product product = createProduct("INV-BELI-2", 0, 4_000);
        PurchaseDetail purchase = purchases.create(owner, supplierId,
                List.of(new PurchaseItemInput(product.id(), null, 3, 4_000, 0, 0, null, null)),
                0, 0, 0, null);

        assertThrows(IllegalArgumentException.class, () -> purchases.receive(owner,
                purchase.purchase().id(), java.util.Map.of(purchase.items().get(0).id(), 4L)));
        assertEquals(0L, stock(product.id()));
        assertEquals(0, countMovement("purchase"));
    }

    @Test
    void penyesuaianStokNegatifDitolakSaatStokTidakCukup() {
        Product product = createProduct("INV-ADJUST-1", 3, 2_000);

        assertThrows(IllegalStateException.class, () -> inventory.adjust(owner,
                new com.umkm.smartpos.domain.model.StockAdjustment(
                        product.id(), null, -5, "Stok rusak")));
        assertEquals(3L, stock(product.id()));
        assertEquals(0, countMovement("adjustment"));

        inventory.adjust(owner, new com.umkm.smartpos.domain.model.StockAdjustment(
                product.id(), null, 2, "Stok ditemukan"));
        assertEquals(5L, stock(product.id()));
        assertEquals(1, countMovement("adjustment"));
    }

    @Test
    void opnameMenerapkanSelisihSekaliSaja() {
        Product product = createProduct("INV-OPNAME-1", 3, 1_500);
        long opnameId = inventory.createOpname(owner,
                List.of(new OpnameItemInput(product.id(), null, 5, "Hitung ulang")), "Opname uji");

        assertEquals(1, inventory.opnameItems(owner, opnameId).size());
        assertEquals(2L, inventory.opnameItems(owner, opnameId).get(0).difference());
        assertEquals(3L, stock(product.id()));

        inventory.completeOpname(owner, opnameId);
        assertEquals(5L, stock(product.id()));
        assertEquals(1, countMovement("opname"));
        assertEquals("completed", inventory.opnames(owner).stream()
                .filter(value -> value.id() == opnameId).findFirst().orElseThrow().status());

        assertThrows(IllegalStateException.class, () -> inventory.completeOpname(owner, opnameId));
        assertEquals(5L, stock(product.id()));
        assertEquals(1, countMovement("opname"));
    }

    @Test
    void returDisetujuiMengembalikanStokHanyaUntukBarangBaik() {
        Product good = createProduct("INV-RET-GOOD", 10, 10_000);
        Product damaged = createProduct("INV-RET-DAMAGED", 10, 7_000);
        SaleDetail sale = sell(good, 2, damaged, 1);
        SaleItem goodLine = sale.items().stream()
                .filter(item -> item.productId() == good.id()).findFirst().orElseThrow();
        SaleItem damagedLine = sale.items().stream()
                .filter(item -> item.productId() == damaged.id()).findFirst().orElseThrow();

        long returnId = returns.request(owner, sale.sale().id(), List.of(
                new SaleReturnItemInput(goodLine.id(), 2, "good"),
                new SaleReturnItemInput(damagedLine.id(), 1, "damaged")), "Barang tidak sesuai");

        assertEquals(8L, stock(good.id()));
        assertEquals(9L, stock(damaged.id()));
        assertEquals(0, countMovement("return"));
        assertEquals(27_000L, returns.list(owner).stream()
                .filter(value -> value.id() == returnId).findFirst().orElseThrow().refundAmount());

        returns.approve(owner, returnId);

        assertEquals(10L, stock(good.id()));
        assertEquals(9L, stock(damaged.id()));
        assertEquals(1, countMovement("return"));
        assertEquals(1, returns.items(owner, returnId).stream()
                .filter(item -> item.restockedQuantity() > 0).count());

        assertThrows(IllegalArgumentException.class, () -> returns.request(owner,
                sale.sale().id(), List.of(new SaleReturnItemInput(goodLine.id(), 1, "good")),
                "Retur ganda"));
    }

    @Test
    void returTanpaPersetujuanTidakMengubahStok() {
        Product product = createProduct("INV-RET-PENDING", 5, 3_000);
        SaleDetail sale = sell(product, 1, null, 0);
        SaleItem line = sale.items().get(0);

        returns.request(owner, sale.sale().id(),
                List.of(new SaleReturnItemInput(line.id(), 1, "good")), "Retur uji");

        assertEquals(4L, stock(product.id()));
        assertEquals(0, countMovement("return"));
    }

    private Supplier createSupplier(String code) {
        return suppliers.save(owner, new Supplier(0, 1, code, "Supplier " + code, null, null,
                null, null, 0, null, true, "", ""));
    }

    private Product createProduct(String sku, int stock, long price) {
        return products.save(owner, new Product(0, 1, sku, null, "Produk " + sku, null,
                null, null, pcsUnitId, price / 2, price, price, stock, 0, null,
                true, 0, false, "", ""), List.of());
    }

    private SaleDetail sell(Product first, int firstQty, Product second, int secondQty) {
        java.util.List<CartItem> items = new java.util.ArrayList<>();
        long total = first.sellingPrice() * firstQty;
        items.add(new CartItem(first.id(), null, first.name(), first.sku(), first.unitId(),
                first.sellingPrice(), firstQty, 0, first.purchasePrice()));
        if (second != null) {
            total += second.sellingPrice() * secondQty;
            items.add(new CartItem(second.id(), null, second.name(), second.sku(), second.unitId(),
                    second.sellingPrice(), secondQty, 0, second.purchasePrice()));
        }
        SaleRequest request = new SaleRequest(null, null, items,
                List.of(new PaymentInput("cash", total, null)), 0, 0, 0, "Uji retur",
                UUID.randomUUID().toString());
        return sales.create(owner, request);
    }

    private long stock(long productId) {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT COALESCE((SELECT SUM(quantity) FROM stock_balances
                                      WHERE outlet_id = 1 AND product_id = ?
                                        AND IFNULL(variant_id, 0) = 0),
                                     (SELECT stock_quantity FROM products WHERE id = ?), 0)
                     """)) {
            ps.setLong(1, productId);
            ps.setLong(2, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca saldo stok uji", e);
        }
    }

    private int countMovement(String type) {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM stock_movements WHERE movement_type = ?")) {
            ps.setString(1, type);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung pergerakan stok", e);
        }
    }
}
