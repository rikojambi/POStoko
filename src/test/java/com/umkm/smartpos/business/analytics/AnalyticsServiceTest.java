package com.umkm.smartpos.business.analytics;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.AccessDeniedException;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.business.master.ProductService;
import com.umkm.smartpos.business.pos.SaleService;
import com.umkm.smartpos.data.repository.AnalyticsRepository;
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
import com.umkm.smartpos.domain.model.AnalyticsSnapshot;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CartItem;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleRequest;
import com.umkm.smartpos.domain.model.User;
import com.umkm.smartpos.util.DateTimeUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian analitik dari data SQLite nyata, bukan angka statis. */
class AnalyticsServiceTest {

    private static final Set<String> SEMUA_PERMISSION = Set.of(
            PermissionCode.PRODUCT_VIEW, PermissionCode.PRODUCT_CREATE,
            PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE,
            PermissionCode.ANALYTICS_VIEW);

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private ProductService products;
    private SaleService sales;
    private AnalyticsService analytics;
    private AuthenticatedUser owner;
    private AuthenticatedUser kasir;
    private long unitId;
    private String from;
    private String to;
    private String earlierIso;
    private String laterIso;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        UserRepository userRepo = new UserRepository(test.database());
        long ownerId = userRepo.create("owner", "Owner", new BCryptPasswordHasher().hash("owner123"), "owner");
        long kasirId = userRepo.create("kasir", "Kasir", new BCryptPasswordHasher().hash("kasir123"), "kasir");
        User ownerRow = userRepo.findById(ownerId).orElseThrow();
        User kasirRow = userRepo.findById(kasirId).orElseThrow();
        owner = new AuthenticatedUser(ownerRow, Set.of("owner"), SEMUA_PERMISSION);
        kasir = new AuthenticatedUser(kasirRow, Set.of("kasir"),
                Set.of(PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE));

        PermissionService permissions = new PermissionService();
        AuditService audit = new AuditService(new AuditRepository(test.database()));
        UnitRepository unitRepo = new UnitRepository(test.database());
        ProductRepository productRepo = new ProductRepository(test.database());
        CategoryRepository categoryRepo = new CategoryRepository(test.database());
        CustomerRepository customerRepo = new CustomerRepository(test.database());
        AppSettingsRepository settings = new AppSettingsRepository(test.database());
        StockRepository stockRepo = new StockRepository(test.database());
        SaleRepository saleRepo = new SaleRepository(test.database());
        Clock clock = Clock.systemDefaultZone();

        products = new ProductService(test.database(), productRepo, categoryRepo, unitRepo,
                permissions, audit, 1L);
        sales = new SaleService(test.database(), saleRepo, stockRepo, productRepo, customerRepo,
                settings, permissions, audit, clock, 1L);
        analytics = new AnalyticsService(new AnalyticsRepository(test.database()), permissions,
                audit, 1L);

        unitId = unitRepo.findAll().stream().filter(unit -> "PCS".equals(unit.code()))
                .findFirst().orElseThrow().id();
        LocalDate today = LocalDate.now();
        from = today.minusDays(7).format(DateTimeUtil.DISPLAY_DATE);
        to = today.format(DateTimeUtil.DISPLAY_DATE);
        earlierIso = DateTimeUtil.iso(LocalDateTime.of(today.minusDays(2), LocalTime.of(10, 0)));
        laterIso = DateTimeUtil.iso(LocalDateTime.of(today.minusDays(1), LocalTime.of(17, 0)));
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void agregatHarianBulananDanProdukTerlarisBerasalDariTransaksi() {
        Product cepat = product("ANA-CEPAT", 20_000, 10_000, 20, 0);
        Product lambat = product("ANA-LAMBAT", 15_000, 12_000, 10, 0);
        SaleDetail pertama = sell(cepat, 2);
        SaleDetail kedua = sell(lambat, 1);
        setSaleTime(pertama.sale().id(), earlierIso);
        setSaleTime(kedua.sale().id(), laterIso);

        AnalyticsSnapshot snapshot = analytics.snapshot(owner, from, to);

        assertEquals(2, snapshot.dailySales().size());
        assertEquals(earlierIso.substring(0, 10), snapshot.dailySales().get(0).period());
        assertEquals(40_000, snapshot.dailySales().get(0).revenue());
        assertEquals(15_000, snapshot.dailySales().get(1).revenue());
        assertFalse(snapshot.monthlySales().isEmpty());
        assertEquals(55_000, snapshot.monthlySales().stream()
                .mapToLong(value -> value.revenue()).sum());

        assertEquals(2, snapshot.topProducts().size());
        assertEquals(cepat.id(), snapshot.topProducts().get(0).productId());
        assertEquals(2, snapshot.topProducts().get(0).quantity());
        assertEquals(20_000, snapshot.topProducts().get(0).profit());
        assertEquals(15_000, snapshot.topProducts().get(1).revenue());

        assertEquals(2, snapshot.hourlySales().size());
        assertEquals(10, snapshot.hourlySales().get(0).hour());
        assertEquals(17, snapshot.hourlySales().get(1).hour());
    }

    @Test
    void rekomendasiStokMenipisProdukLambatDanJamSibukDihasilkanDariData() {
        Product cepat = product("ANA-STOK", 20_000, 10_000, 20, 100);
        Product diam = product("ANA-DIAM", 25_000, 15_000, 5, 0);
        SaleDetail sale = sell(cepat, 1);
        setSaleTime(sale.sale().id(), earlierIso);

        AnalyticsSnapshot snapshot = analytics.snapshot(owner, from, to);

        assertTrue(snapshot.recommendations().stream()
                .anyMatch(row -> "stok".equals(row.type()) && row.title().contains("ANA-STOK")));
        assertTrue(snapshot.recommendations().stream()
                .anyMatch(row -> "promosi".equals(row.type()) && row.title().contains("ANA-DIAM")));
        assertTrue(snapshot.recommendations().stream()
                .anyMatch(row -> "operasional".equals(row.type()) && row.title().contains("10:00")));
    }

    @Test
    void tanpaTransaksiAgregatKosongDanJamSibukTidakDibuat() {
        product("ANA-KOSONG", 10_000, 5_000, 10, 0);
        AnalyticsSnapshot snapshot = analytics.snapshot(owner, from, to);

        assertTrue(snapshot.dailySales().isEmpty());
        assertTrue(snapshot.topProducts().isEmpty());
        assertTrue(snapshot.hourlySales().isEmpty());
        assertFalse(snapshot.recommendations().isEmpty());
        assertTrue(snapshot.recommendations().stream()
                .noneMatch(row -> "operasional".equals(row.type())));
    }

    @Test
    void kasirDitolakDanRentangTanggalDivolidasi() {
        assertThrows(AccessDeniedException.class, () -> analytics.snapshot(kasir, from, to));
        assertThrows(IllegalArgumentException.class, () -> analytics.snapshot(owner, "hari ini", to));
        assertThrows(IllegalArgumentException.class, () -> analytics.snapshot(owner, to, from));
    }

    private Product product(String sku, long price, long cost, int stock, int minStock) {
        return products.save(owner, new Product(0, 1, sku, null, "Produk " + sku, null,
                null, null, unitId, cost, price, price, stock, minStock, null,
                true, 0, false, "", ""), List.of());
    }

    private SaleDetail sell(Product product, int quantity) {
        long total = product.sellingPrice() * quantity;
        SaleRequest request = new SaleRequest(null, null,
                List.of(new CartItem(product.id(), null, product.name(), product.sku(),
                        product.unitId(), product.sellingPrice(), quantity, 0,
                        product.purchasePrice())),
                List.of(new PaymentInput("cash", total, null)), 0, 0, 0, "Uji analitik",
                UUID.randomUUID().toString());
        return sales.create(owner, request);
    }

    private void setSaleTime(long saleId, String timestamp) {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE sales SET created_at = ?, updated_at = ? WHERE id = ?")) {
            ps.setString(1, timestamp);
            ps.setString(2, timestamp);
            ps.setLong(3, saleId);
            if (ps.executeUpdate() != 1) {
                throw new IllegalStateException("Transaksi uji tidak ditemukan.");
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengatur waktu transaksi uji", e);
        }
    }
}
