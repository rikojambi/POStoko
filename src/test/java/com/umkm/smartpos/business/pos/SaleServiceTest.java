package com.umkm.smartpos.business.pos;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.business.master.ProductService;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.CategoryRepository;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.data.repository.UnitRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CartItem;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleRequest;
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
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian transaksi kasir Tahap 3 dengan SQLite nyata. */
class SaleServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private ProductRepository productRepo;
    private SaleRepository saleRepo;
    private StockRepository stockRepo;
    private ProductService products;
    private SaleService sales;
    private SaleHoldService holds;
    private AuthenticatedUser kasir;
    private long pcsUnitId;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        UserRepository userRepo = new UserRepository(test.database());
        long userId = userRepo.create("kasir", "Kasir Satu",
                new BCryptPasswordHasher().hash("kasir123"), "kasir");
        User user = userRepo.findById(userId).orElseThrow();
        kasir = new AuthenticatedUser(user, Set.of("kasir"), Set.of(
                PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE,
                PermissionCode.SALE_RECEIPT_PRINT, PermissionCode.PRODUCT_VIEW,
                PermissionCode.PRODUCT_CREATE));

        PermissionService permissions = new PermissionService();
        AuditService audit = new AuditService(new AuditRepository(test.database()));
        CategoryRepository categoryRepo = new CategoryRepository(test.database());
        UnitRepository unitRepo = new UnitRepository(test.database());
        productRepo = new ProductRepository(test.database());
        CustomerRepository customerRepo = new CustomerRepository(test.database());
        AppSettingsRepository settings = new AppSettingsRepository(test.database());
        saleRepo = new SaleRepository(test.database());
        stockRepo = new StockRepository(test.database());

        products = new ProductService(test.database(), productRepo, categoryRepo, unitRepo,
                permissions, audit, 1L);
        sales = new SaleService(test.database(), saleRepo, stockRepo, productRepo, customerRepo,
                settings, permissions, audit,
                Clock.fixed(Instant.parse("2026-11-26T10:15:30Z"), ZoneId.systemDefault()), 1L);
        holds = new SaleHoldService(test.database(), saleRepo, permissions, audit,
                Clock.systemDefaultZone(), 1L);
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
    void transaksiBerhasilMengurangiStokDanMenyimpanDetail() {
        Product product = createProduct("PROD-SALE-OK", 5, 15_000);
        SaleRequest request = request(product, 2, "idem-ok-1", 0);

        SaleDetail detail = sales.create(kasir, request);

        assertEquals("completed", detail.sale().status());
        assertTrue(detail.sale().invoiceNo().startsWith("INV/"));
        assertEquals(30_000, detail.sale().totalAmount());
        assertEquals(1, detail.items().size());
        assertEquals(1, detail.payments().size());
        assertEquals(3L, productRepo.findById(product.id()).orElseThrow().stockQuantity());
        assertEquals(3L, balance(product.id()));
        assertEquals(1, count("sales"));
        assertEquals(1, count("stock_movements"));
        assertEquals(1, count("sale_payments"));
    }

    @Test
    void stokTidakCukupMembatalkanTransaksiTanpaPerubahanStok() {
        Product product = createProduct("PROD-SALE-GAGAL", 2, 10_000);
        SaleRequest request = new SaleRequest(null, null,
                List.of(new CartItem(product.id(), null, product.name(), product.sku(),
                        product.unitId(), product.sellingPrice(), 10, 0, product.purchasePrice())),
                List.of(new PaymentInput("cash", 100_000, null)), 0, 0, 0, null, "idem-gagal-1");

        assertThrows(IllegalStateException.class, () -> sales.create(kasir, request));
        assertEquals(2L, productRepo.findById(product.id()).orElseThrow().stockQuantity());
        assertEquals(0, count("sales"));
        assertEquals(0, count("stock_movements"));
    }

    @Test
    void doubleSubmitDenganKunciSamaDitolak() {
        Product product = createProduct("PROD-SALE-IDEM", 10, 20_000);
        SaleRequest request = request(product, 1, "idem-double-1", 0);

        sales.create(kasir, request);
        assertThrows(IllegalStateException.class, () -> sales.create(kasir, request));

        assertEquals(1, count("sales"));
        assertEquals(1, count("stock_movements"));
        assertEquals(9L, productRepo.findById(product.id()).orElseThrow().stockQuantity());
    }

    @Test
    void pembayaranTidakSamaDenganTotalDitolak() {
        Product product = createProduct("PROD-SALE-BAYAR", 5, 12_000);
        SaleRequest request = new SaleRequest(null, null,
                List.of(new CartItem(product.id(), null, product.name(), product.sku(),
                        product.unitId(), product.sellingPrice(), 2, 0, product.purchasePrice())),
                List.of(new PaymentInput("cash", 20_000, null)), 0, 0, 0, null, "idem-bayar-1");

        assertThrows(IllegalArgumentException.class, () -> sales.create(kasir, request));
        assertEquals(5L, productRepo.findById(product.id()).orElseThrow().stockQuantity());
        assertEquals(0, count("sales"));
    }

    @Test
    void multiPembayaranDanPajakDihitungDariDatabase() {
        Product product = createProduct("PROD-SALE-PAJAK", 5, 100_000);
        SaleRequest request = new SaleRequest(null, null,
                List.of(new CartItem(product.id(), null, product.name(), product.sku(),
                        product.unitId(), product.sellingPrice(), 1, 0, product.purchasePrice())),
                List.of(new PaymentInput("cash", 50_000, null),
                        new PaymentInput("qris", 57_000, "QR-1")),
                0, 7, 0, "Transaksi uji", "idem-pajak-1");

        SaleDetail detail = sales.create(kasir, request);
        assertEquals(107_000, detail.sale().taxAmount() + detail.sale().subtotal());
        assertEquals(7_000, detail.sale().taxAmount());
        assertEquals(107_000, detail.sale().totalAmount());
        assertEquals(2, detail.payments().size());
        assertEquals(1, sales.history(kasir, "uji").size());
    }

    @Test
    void holdDanResumeKeranjangBerfungsi() {
        Product product = createProduct("PROD-SALE-HOLD", 5, 8_000);
        SaleRequest cart = request(product, 1, "tidak-dipakai", 0);

        assertTrue(holds.hold(kasir, cart).id() > 0);
        assertEquals(1, holds.holds(kasir).size());
        long holdId = holds.holds(kasir).get(0).id();
        SaleRequest resumed = holds.resume(kasir, holdId);
        assertEquals(1, resumed.items().size());
        assertTrue(holds.holds(kasir).isEmpty());
    }

    private Product createProduct(String sku, int stock, long price) {
        return products.save(kasir, new Product(0, 1, sku, null, "Produk " + sku, null,
                null, null, pcsUnitId, price / 2, price, price, stock, 0, null,
                true, 0, false, "", ""), List.of());
    }

    private SaleRequest request(Product product, int quantity, String key, long discount) {
        long total = product.sellingPrice() * quantity - discount;
        return new SaleRequest(null, null,
                List.of(new CartItem(product.id(), null, product.name(), product.sku(),
                        product.unitId(), product.sellingPrice(), quantity, 0,
                        product.purchasePrice())),
                List.of(new PaymentInput("cash", total, null)), discount, 0, 0, null, key);
    }

    private long balance(long productId) {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT COALESCE(SUM(quantity), 0) FROM stock_balances
                     WHERE outlet_id = 1 AND product_id = ? AND IFNULL(variant_id, 0) = 0
                     """)) {
            ps.setLong(1, productId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca saldo stok uji", e);
        }
    }

    private int count(String table) {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM " + table);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menghitung " + table, e);
        }
    }
}
