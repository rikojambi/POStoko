package com.umkm.smartpos.business.finance;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.business.inventory.ReturnService;
import com.umkm.smartpos.business.master.ProductService;
import com.umkm.smartpos.business.pos.SaleService;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.CashRepository;
import com.umkm.smartpos.data.repository.CategoryRepository;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.data.repository.ExpenseRepository;
import com.umkm.smartpos.data.repository.FinanceRepository;
import com.umkm.smartpos.data.repository.InventoryRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.ReturnRepository;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.data.repository.UnitRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.CartItem;
import com.umkm.smartpos.domain.model.CashSession;
import com.umkm.smartpos.domain.model.PaymentInput;
import com.umkm.smartpos.domain.model.Product;
import com.umkm.smartpos.domain.model.SaleDetail;
import com.umkm.smartpos.domain.model.SaleRequest;
import com.umkm.smartpos.domain.model.SaleReturnItemInput;
import com.umkm.smartpos.domain.model.ShiftSummary;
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
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian kas, pengeluaran, dan laporan keuangan dengan SQLite nyata. */
class FinanceServiceTest {

    private static final Set<String> SEMUA_PERMISSION = Set.of(
            PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE, PermissionCode.PRODUCT_VIEW,
            PermissionCode.PRODUCT_CREATE,
            PermissionCode.STOCK_VIEW, PermissionCode.RETURN_VIEW, PermissionCode.RETURN_CREATE,
            PermissionCode.RETURN_APPROVE, PermissionCode.CASH_SHIFT, PermissionCode.CASH_VIEW,
            PermissionCode.EXPENSE_MANAGE, PermissionCode.REPORT_SALES_VIEW,
            PermissionCode.REPORT_PROFIT_VIEW);

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private ProductService products;
    private SaleService sales;
    private CashService cash;
    private ExpenseService expenses;
    private FinanceService finance;
    private ReturnService returns;
    private CashRepository cashRepo;
    private PermissionService permissions;
    private AuthenticatedUser owner;
    private AuthenticatedUser kasir;
    private long pcsUnitId;
    private String today;
    private String todayIso;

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
                Set.of(PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE,
                        PermissionCode.PRODUCT_VIEW, PermissionCode.CASH_VIEW));

        permissions = new PermissionService();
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
        cashRepo = new CashRepository(test.database());
        cash = new CashService(test.database(), cashRepo, permissions, audit, clock, 1L);
        ExpenseRepository expenseRepo = new ExpenseRepository(test.database());
        expenses = new ExpenseService(test.database(), expenseRepo, cashRepo,
                permissions, audit, 1L);
        finance = new FinanceService(new FinanceRepository(test.database(), expenseRepo),
                permissions, audit, 1L);
        returns = new ReturnService(test.database(), new ReturnRepository(test.database()),
                saleRepo, stockRepo, settings, cashRepo, permissions, audit, clock, 1L);

        pcsUnitId = unitRepo.findAll().stream().filter(unit -> "PCS".equals(unit.code()))
                .findFirst().orElseThrow().id();
        today = LocalDate.now().format(DateTimeUtil.DISPLAY_DATE);
        todayIso = LocalDate.now().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE);
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void bukaDanTutupShiftMenghitungExpectedCashDanSelisih() {
        CashSession opened = cash.openShift(owner, 100_000, "Shift pagi");
        assertEquals("open", opened.status());
        assertEquals(1, cashRepo.movements(opened.id()).size());

        sell(createProduct("FIN-CASH-1", 20, 25_000), 1, "cash", opened.id());
        cash.recordMovement(owner, "out", 5_000, "Beli galon");

        ShiftSummary summary = cash.summary(owner, opened.id());
        assertEquals(25_000, summary.cashSales());
        assertEquals(5_000, summary.expenses());
        assertEquals(120_000, summary.expectedCash());

        CashSession closed = cash.closeShift(owner, opened.id(), 118_000, "Selisih 2 ribu");
        assertEquals("closed", closed.status());
        assertEquals(120_000, closed.expectedCash());
        assertEquals(118_000, closed.actualCash());
        assertEquals(-2_000, closed.differenceAmount());
    }

    @Test
    void shiftGandaDanPenutupanUlangDitolak() {
        CashSession first = cash.openShift(owner, 50_000, null);
        assertThrows(IllegalStateException.class, () -> cash.openShift(owner, 50_000, null));
        cash.closeShift(owner, first.id(), 50_000, null);
        assertThrows(IllegalStateException.class, () -> cash.closeShift(owner, first.id(), 50_000, null));
    }

    @Test
    void pengeluaranTunaiMencatatKasKeluarDanMasukLaporan() {
        CashSession session = cash.openShift(owner, 80_000, null);
        long expenseId = expenses.create(owner, "Operasional", "Beli sabun", 10_000,
                today, "cash", "BUKTI-1", true);
        assertTrue(expenseId > 0);

        assertEquals(1, expenses.list(owner, today, today).size());
        assertEquals(todayIso, expenseDateIso());
        assertEquals(70_000, cash.summary(owner, session.id()).expectedCash());

        long outCount = cashRepo.movements(session.id()).stream()
                .filter(movement -> "expense".equals(movement.type())).count();
        assertEquals(1, outCount);
        assertEquals(10_000, finance.profit(owner, today, today).operatingExpense());
    }

    @Test
    void laporanLabaRugiDanArusKasMemakaiTransaksiReturDanPengeluaranNyata() {
        CashSession session = cash.openShift(owner, 100_000, null);
        Product product = createProduct("FIN-PROFIT-1", 10, 60_000);
        SaleDetail sale = sell(product, 2, "cash", session.id());

        long returnId = returns.request(owner, sale.sale().id(),
                List.of(new SaleReturnItemInput(sale.items().get(0).id(), 1, "good")), "Salah kirim");
        returns.approve(owner, returnId);
        expenses.create(owner, "Operasional", "Listrik", 15_000, today, "transfer", null, false);

        var report = finance.profit(owner, today, today);
        assertEquals(120_000, report.revenue());
        assertEquals(60_000, report.refunds());
        assertEquals(60_000, report.cogs());
        assertEquals(0, report.grossProfit());
        assertEquals(15_000, report.operatingExpense());
        assertEquals(-15_000, report.netProfit());
        assertEquals(1, report.transactionCount());

        var flow = finance.cashFlow(owner, today, today);
        assertEquals(1, flow.size());
        assertEquals(todayIso, flow.get(0).date());
        assertEquals(120_000, flow.get(0).cashIn());
        assertEquals(75_000, flow.get(0).cashOut());
        assertEquals(45_000, flow.get(0).net());
        assertEquals(1, cashRepo.movements(session.id()).stream()
                .filter(movement -> "refund".equals(movement.type())).count());
    }

    @Test
    void kasirTidakDapatMengelolaKasAtauMelihatLaba() {
        assertThrows(com.umkm.smartpos.business.auth.AccessDeniedException.class,
                () -> cash.openShift(kasir, 10_000, null));
        assertThrows(com.umkm.smartpos.business.auth.AccessDeniedException.class,
                () -> expenses.create(kasir, "Operasional", "Sabun", 1_000, today, "cash", null, false));
        assertThrows(com.umkm.smartpos.business.auth.AccessDeniedException.class,
                () -> finance.profit(kasir, today, today));
        assertThrows(com.umkm.smartpos.business.auth.AccessDeniedException.class,
                () -> finance.cashFlow(kasir, today, today));
    }

    @Test
    void rentangTanggalSalahDitolak() {
        assertThrows(IllegalArgumentException.class, () -> finance.profit(owner, "hari ini", today));
        assertThrows(IllegalArgumentException.class, () -> finance.profit(owner, today, "01/01/2020"));
        assertThrows(IllegalArgumentException.class, () -> finance.cashFlow(owner, "32/01/2026", today));
    }

    private Product createProduct(String sku, int stock, long price) {
        return products.save(owner, new Product(0, 1, sku, null, "Produk " + sku, null,
                null, null, pcsUnitId, price / 2, price, price, stock, 0, null,
                true, 0, false, "", ""), List.of());
    }

    private SaleDetail sell(Product product, int quantity, String method, Long shiftId) {
        long total = product.sellingPrice() * quantity;
        SaleRequest request = new SaleRequest(null, shiftId,
                List.of(new CartItem(product.id(), null, product.name(), product.sku(),
                        product.unitId(), product.sellingPrice(), quantity, 0,
                        product.purchasePrice())),
                List.of(new PaymentInput(method, total, null)), 0, 0, 0, "Uji keuangan",
                UUID.randomUUID().toString());
        return sales.create(owner, request);
    }

    private String expenseDateIso() {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT expense_date FROM expenses LIMIT 1");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : "";
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal membaca tanggal pengeluaran uji", e);
        }
    }
}
