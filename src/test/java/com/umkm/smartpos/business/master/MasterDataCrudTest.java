package com.umkm.smartpos.business.master;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.AccessDeniedException;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.CategoryRepository;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.SupplierRepository;
import com.umkm.smartpos.data.repository.UnitConversionRepository;
import com.umkm.smartpos.data.repository.UnitRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.Category;
import com.umkm.smartpos.domain.model.Customer;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.ProductVariant;
import com.umkm.smartpos.domain.model.Supplier;
import com.umkm.smartpos.domain.model.Unit;
import com.umkm.smartpos.domain.model.UnitConversion;
import com.umkm.smartpos.domain.model.User;
import com.umkm.smartpos.util.DateTimeUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian CRUD master data Tahap 2 menggunakan database SQLite nyata. */
class MasterDataCrudTest {

    private static final Set<String> SEMUA_PERMISSION = Set.of(
            PermissionCode.DASHBOARD_VIEW,
            PermissionCode.PRODUCT_VIEW,
            PermissionCode.PRODUCT_CREATE,
            PermissionCode.PRODUCT_EDIT,
            PermissionCode.PRODUCT_DELETE,
            PermissionCode.CATEGORY_MANAGE,
            PermissionCode.SUPPLIER_MANAGE,
            PermissionCode.CUSTOMER_VIEW,
            PermissionCode.CUSTOMER_MANAGE);

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private CategoryRepository categoryRepo;
    private UnitRepository unitRepo;
    private UnitConversionRepository conversionRepo;
    private ProductRepository productRepo;
    private SupplierRepository supplierRepo;
    private CustomerRepository customerRepo;
    private CategoryService categories;
    private UnitService units;
    private ProductService products;
    private SupplierService suppliers;
    private CustomerService customers;
    private AuthenticatedUser owner;
    private AuthenticatedUser pembaca;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        UserRepository userRepo = new UserRepository(test.database());
        long userId = userRepo.create("owner", "Owner", new BCryptPasswordHasher().hash("owner123"), "owner");
        User user = userRepo.findById(userId).orElseThrow();
        owner = new AuthenticatedUser(user, Set.of("owner"), SEMUA_PERMISSION);
        pembaca = new AuthenticatedUser(user, Set.of("kasir"),
                Set.of(PermissionCode.PRODUCT_VIEW, PermissionCode.CUSTOMER_VIEW));

        PermissionService permissions = new PermissionService();
        AuditService audit = new AuditService(new AuditRepository(test.database()));
        categoryRepo = new CategoryRepository(test.database());
        unitRepo = new UnitRepository(test.database());
        conversionRepo = new UnitConversionRepository(test.database());
        productRepo = new ProductRepository(test.database());
        supplierRepo = new SupplierRepository(test.database());
        customerRepo = new CustomerRepository(test.database());

        categories = new CategoryService(categoryRepo, productRepo, permissions, audit, 1L);
        units = new UnitService(unitRepo, conversionRepo, permissions, audit);
        products = new ProductService(test.database(), productRepo, categoryRepo, unitRepo,
                permissions, audit, 1L);
        suppliers = new SupplierService(supplierRepo, permissions, audit, 1L);
        customers = new CustomerService(customerRepo, permissions, audit, 1L);
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void kategoriCreateUpdateArchiveDanKodeBisaDipakaiUlang() throws Exception {
        Category created = categories.save(owner,
                new Category(0, 1, null, "CAT-TEST", "Bumbu", "B", 1, true, "", ""));
        assertTrue(created.id() > 0);
        assertEquals("Bumbu", categoryRepo.findById(created.id()).orElseThrow().name());
        assertTrue(categories.list(owner).stream().anyMatch(c -> c.id() == created.id()));

        categories.save(owner, new Category(created.id(), 1, null, "CAT-TEST-2",
                "Bumbu Masak", "BM", 2, true, created.createdAt(), created.updatedAt()));
        assertEquals("Bumbu Masak", categoryRepo.findById(created.id()).orElseThrow().name());

        categories.archive(owner, created.id());
        assertTrue(categoryRepo.findById(created.id()).isEmpty());
        assertTrue(archivedCode("categories", created.id()).endsWith("-ARSIP"));

        Category reused = categories.save(owner,
                new Category(0, 1, null, "CAT-TEST-2", "Bumbu Baru", "BB", 3, true, "", ""));
        assertTrue(reused.id() > 0);
        assertThrows(AccessDeniedException.class, () -> categories.save(pembaca,
                new Category(0, 1, null, "CAT-X", "Bumbu X", null, 0, true, "", "")));
    }

    @Test
    void satuanDanKonversiCreateUpdateHapusDanNonaktifTersimpan() {
        Unit created = units.save(owner, new Unit(0, "BOX", "Box", true, ""));
        assertTrue(created.id() > 0);
        assertEquals("Box", unitRepo.findById(created.id()).orElseThrow().name());
        assertTrue(units.list(owner).stream().anyMatch(u -> u.id() == created.id()));

        units.save(owner, new Unit(created.id(), "BOX", "Kotak", true, created.createdAt()));
        assertEquals("Kotak", unitRepo.findById(created.id()).orElseThrow().name());

        long pcsId = unitId("PCS");
        units.saveConversion(owner, created.id(), pcsId, 6.5);
        List<UnitConversion> conversionList = conversionsOf(created.id(), pcsId);
        assertEquals(1, conversionList.size());
        assertEquals(6.5, conversionList.get(0).factor(), 0.0001);

        units.saveConversion(owner, created.id(), pcsId, 12);
        conversionList = conversionsOf(created.id(), pcsId);
        assertEquals(1, conversionList.size());
        assertEquals(12, conversionList.get(0).factor(), 0.0001);

        units.deleteConversion(owner, conversionList.get(0).id());
        assertTrue(conversionsOf(created.id(), pcsId).isEmpty());

        units.deactivate(owner, created.id());
        assertFalse(unitRepo.findById(created.id()).orElseThrow().active());
        assertThrows(AccessDeniedException.class, () -> units.save(pembaca,
                new Unit(0, "XUNIT", "Satuan X", true, "")));
    }

    @Test
    void supplierCreateUpdateArchiveDanKodeBisaDipakaiUlang() throws Exception {
        Supplier created = suppliers.save(owner, new Supplier(0, 1, "SUP-TEST", "PT Bumbu",
                "Jl. Raya 1", "Pak Budi", "081234567890", "budi@example.com",
                30, "Catatan", true, "", ""));
        assertTrue(created.id() > 0);
        assertEquals("PT Bumbu", supplierRepo.findById(created.id()).orElseThrow().name());
        assertTrue(suppliers.list(owner).stream().anyMatch(s -> s.id() == created.id()));

        suppliers.save(owner, new Supplier(created.id(), 1, "SUP-TEST", "PT Bumbu Nusantara",
                "Jl. Raya 2", "Pak Budi", "081234567890", "budi@example.com",
                45, "Catatan baru", true, created.createdAt(), created.updatedAt()));
        Supplier updated = supplierRepo.findById(created.id()).orElseThrow();
        assertEquals("PT Bumbu Nusantara", updated.name());
        assertEquals(45, updated.paymentTermDays());

        suppliers.archive(owner, created.id());
        assertTrue(supplierRepo.findById(created.id()).isEmpty());
        assertTrue(archivedCode("suppliers", created.id()).endsWith("-ARSIP"));

        Supplier reused = suppliers.save(owner, new Supplier(0, 1, "SUP-TEST", "PT Bumbu Baru",
                null, null, null, null, 0, null, true, "", ""));
        assertTrue(reused.id() > 0);
        assertThrows(AccessDeniedException.class, () -> suppliers.save(pembaca,
                new Supplier(0, 1, "SUP-X", "PT X", null, null, null, null, 0, null, true, "", "")));
    }

    @Test
    void pelangganCreateUpdateArchiveDanKodeBisaDipakaiUlang() throws Exception {
        String joined = DateTimeUtil.iso(LocalDate.now().atStartOfDay());
        Customer created = customers.save(owner, new Customer(0, 1, "CUST-TEST", "Sari",
                "081234567891", "sari@example.com", "Jl. Melati", joined,
                "grosir", "A", true, "", ""));
        assertTrue(created.id() > 0);
        assertEquals("Sari", customerRepo.findById(created.id()).orElseThrow().name());
        assertTrue(customers.list(owner).stream().anyMatch(c -> c.id() == created.id()));
        assertTrue(customers.list(pembaca).stream().anyMatch(c -> c.id() == created.id()));

        customers.save(owner, new Customer(created.id(), 1, "CUST-TEST", "Sari Wulandari",
                "081234567891", "sari@example.com", "Jl. Melati 2", joined,
                "grosir", "A+", true, created.createdAt(), created.updatedAt()));
        Customer updated = customerRepo.findById(created.id()).orElseThrow();
        assertEquals("Sari Wulandari", updated.name());
        assertEquals("A+", updated.classification());

        customers.archive(owner, created.id());
        assertTrue(customerRepo.findById(created.id()).isEmpty());
        assertTrue(archivedCode("customers", created.id()).endsWith("-ARSIP"));

        Customer reused = customers.save(owner, new Customer(0, 1, "CUST-TEST", "Sari Baru",
                null, null, null, joined, "umum", null, true, "", ""));
        assertTrue(reused.id() > 0);
        assertThrows(AccessDeniedException.class, () -> customers.save(pembaca,
                new Customer(0, 1, "CUST-X", "Pelanggan X", null, null, null, joined,
                        "umum", null, true, "", "")));
    }

    @Test
    void produkDanVarianCreateUpdateArchiveTransaksional() throws Exception {
        long pcsId = unitId("PCS");
        Product input = new Product(0, 1, "PROD-TEST-1", "8990000000012", "Indomie Goreng",
                null, "Indomie", "Deskripsi", pcsId,
                9000, 15000, 14000, 5, 2, "Rak A", true, 10, false, "", "");
        List<ProductVariant> variantsAwal = List.of(
                new ProductVariant(0, 0, "VAR-MERAH", "", "Merah", null,
                        9000, 16000, 15000, 3, 1, true, "", ""),
                new ProductVariant(0, 0, "VAR-HITAM", "", "Hitam", null,
                        9000, 17000, 16000, 2, 1, true, "", ""));

        Product saved = products.save(owner, input, variantsAwal);
        assertTrue(saved.id() > 0);
        assertEquals("Indomie Goreng", productRepo.findById(saved.id()).orElseThrow().name());
        List<ProductVariant> variants = products.variants(owner, saved.id());
        assertEquals(2, variants.size());

        ProductVariant merah = variants.stream().filter(v -> "Merah".equals(v.name()))
                .findFirst().orElseThrow();
        ProductVariant hitam = variants.stream().filter(v -> "Hitam".equals(v.name()))
                .findFirst().orElseThrow();

        Product ubahan = new Product(saved.id(), 1, saved.sku(), saved.barcode(),
                "Indomie Goreng Spesial", saved.categoryId(), saved.brand(), saved.description(),
                pcsId, 9000, 16000, 15000, 7, 2, "Rak B", true, 10, false,
                saved.createdAt(), saved.updatedAt());
        List<ProductVariant> variantsUbah = List.of(
                new ProductVariant(merah.id(), saved.id(), merah.sku(), merah.barcode(),
                        "Merah Pedas", merah.optionsJson(), 9000, 17000, 16000,
                        4, 1, true, merah.createdAt(), merah.updatedAt()),
                new ProductVariant(0, saved.id(), "VAR-PUTIH", "", "Putih", null,
                        9000, 18000, 17000, 1, 1, true, "", ""));
        products.save(owner, ubahan, variantsUbah);

        assertEquals("Indomie Goreng Spesial", productRepo.findById(saved.id()).orElseThrow().name());
        List<ProductVariant> setelahUbah = products.variants(owner, saved.id());
        assertEquals(2, setelahUbah.size());
        assertTrue(setelahUbah.stream().anyMatch(v -> "Merah Pedas".equals(v.name())));
        assertTrue(setelahUbah.stream().anyMatch(v -> "Putih".equals(v.name())));
        assertTrue(setelahUbah.stream().noneMatch(v -> "Hitam".equals(v.name())));
        assertTrue(isDeleted("product_variants", hitam.id()));

        products.archive(owner, saved.id());
        assertTrue(productRepo.findById(saved.id()).isEmpty());
        assertTrue(productRepo.findVariants(saved.id(), true).isEmpty());
        assertTrue(archivedSku(saved.id()).endsWith("-ARSIP"));

        Product pakaiSkuLama = new Product(0, 1, "PROD-TEST-1", null, "Indomie Goreng Baru",
                null, null, null, pcsId, 9000, 15000, 14000, 1, 0, null, true, 0, false, "", "");
        assertTrue(products.save(owner, pakaiSkuLama, List.of()).id() > 0);

        assertThrows(AccessDeniedException.class, () -> products.save(pembaca,
                new Product(0, 1, "PROD-X", null, "Produk X", null, null, null,
                        pcsId, 0, 1000, 0, 0, 0, null, true, 0, false, "", ""), List.of()));
        assertThrows(IllegalArgumentException.class, () -> products.save(owner,
                new Product(0, 1, "PROD-BAD", null, "Produk Buruk", null, null, null,
                        pcsId, 0, 0, 0, -1, 0, null, true, 0, false, "", ""), List.of()));
    }

    @Test
    void dashboardMenghitungProdukAktifDanNilaiStok() throws Exception {
        long pcsId = unitId("PCS");
        products.save(owner, new Product(0, 1, "PROD-DASH", null, "Produk Dashboard",
                null, null, null, pcsId, 5000, 10000, 9000, 4, 1, null, true, 0, false, "", ""), List.of());
        products.save(owner, new Product(0, 1, "PROD-DASH-2", null, "Produk Dashboard Dua",
                null, null, null, pcsId, 7000, 20000, 18000, 2, 1, null, false, 0, false, "", ""), List.of());

        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement("""
                     SELECT COUNT(*) AS cnt, COALESCE(SUM(stock_quantity), 0) AS qty,
                            COALESCE(SUM(stock_quantity * selling_price), 0) AS value
                     FROM products WHERE outlet_id = 1 AND is_active = 1 AND deleted_at IS NULL
                     """);
             ResultSet rs = ps.executeQuery()) {
            assertTrue(rs.next());
            assertEquals(1L, rs.getLong("cnt"));
            assertEquals(4L, rs.getLong("qty"));
            assertEquals(40_000L, rs.getLong("value"));
        }
    }

    private long unitId(String code) {
        return unitRepo.findAll().stream()
                .filter(unit -> code.equals(unit.code()))
                .findFirst()
                .orElseThrow()
                .id();
    }

    private List<UnitConversion> conversionsOf(long fromId, long toId) {
        return conversionRepo.findAll().stream()
                .filter(conversion -> conversion.fromUnitId() == fromId && conversion.toUnitId() == toId)
                .toList();
    }

    private String archivedCode(String table, long id) throws SQLException {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT code, deleted_at FROM " + table + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "Data arsip harus tetap tersimpan di database");
                assertNotNull(rs.getString("deleted_at"));
                return rs.getString("code");
            }
        }
    }

    private String archivedSku(long id) throws SQLException {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT sku, deleted_at FROM products WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next(), "Produk arsip harus tetap tersimpan di database");
                assertNotNull(rs.getString("deleted_at"));
                return rs.getString("sku");
            }
        }
    }

    private boolean isDeleted(String table, long id) throws SQLException {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT deleted_at FROM " + table + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getString("deleted_at") != null;
            }
        }
    }
}
