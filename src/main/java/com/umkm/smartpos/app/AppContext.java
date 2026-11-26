package com.umkm.smartpos.app;

import com.umkm.smartpos.business.admin.AdminAuditService;
import com.umkm.smartpos.business.admin.BackupService;
import com.umkm.smartpos.business.admin.UserManagementService;
import com.umkm.smartpos.business.analytics.AnalyticsService;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.AuthService;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.business.dashboard.DashboardService;
import com.umkm.smartpos.business.finance.CashService;
import com.umkm.smartpos.business.finance.ExpenseService;
import com.umkm.smartpos.business.finance.FinanceService;
import com.umkm.smartpos.business.inventory.InventoryService;
import com.umkm.smartpos.business.inventory.PurchaseService;
import com.umkm.smartpos.business.inventory.ReturnService;
import com.umkm.smartpos.business.master.CategoryService;
import com.umkm.smartpos.business.master.CustomerService;
import com.umkm.smartpos.business.master.ProductService;
import com.umkm.smartpos.business.master.SupplierService;
import com.umkm.smartpos.business.master.UnitService;
import com.umkm.smartpos.business.pos.ReceiptService;
import com.umkm.smartpos.business.pos.SaleHoldService;
import com.umkm.smartpos.business.pos.SaleService;
import com.umkm.smartpos.business.settings.SettingsService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.DefaultUserSeeder;
import com.umkm.smartpos.data.MigrationRunner;
import com.umkm.smartpos.data.repository.AnalyticsRepository;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.BackupRepository;
import com.umkm.smartpos.data.repository.CashRepository;
import com.umkm.smartpos.data.repository.CategoryRepository;
import com.umkm.smartpos.data.repository.CustomerRepository;
import com.umkm.smartpos.data.repository.DashboardRepository;
import com.umkm.smartpos.data.repository.ExpenseRepository;
import com.umkm.smartpos.data.repository.FinanceRepository;
import com.umkm.smartpos.data.repository.InventoryRepository;
import com.umkm.smartpos.data.repository.LoginHistoryRepository;
import com.umkm.smartpos.data.repository.OutletRepository;
import com.umkm.smartpos.data.repository.ProductRepository;
import com.umkm.smartpos.data.repository.PurchaseRepository;
import com.umkm.smartpos.data.repository.ReturnRepository;
import com.umkm.smartpos.data.repository.SaleRepository;
import com.umkm.smartpos.data.repository.StockRepository;
import com.umkm.smartpos.data.repository.SupplierRepository;
import com.umkm.smartpos.data.repository.UnitConversionRepository;
import com.umkm.smartpos.data.repository.UnitRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.presentation.common.ThemeManager;

import java.time.Clock;
import java.util.Map;

/** Composition root: merakit seluruh dependency aplikasi. */
public final class AppContext {

    private final DatabaseManager database;
    private final Clock clock;
    private final AppSettingsRepository settingsRepository;
    private final UserRepository userRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final AuditRepository auditRepository;
    private final DashboardRepository dashboardRepository;
    private final PasswordHasher passwordHasher;
    private final PermissionService permissionService;
    private final AuditService auditService;
    private final AuthService authService;
    private final long outletId;
    private final DashboardService dashboardService;
    private final CategoryService categoryService;
    private final UnitService unitService;
    private final ProductService productService;
    private final SupplierService supplierService;
    private final CustomerService customerService;
    private final SaleService saleService;
    private final SaleHoldService saleHoldService;
    private final ReceiptService receiptService;
    private final PurchaseService purchaseService;
    private final InventoryService inventoryService;
    private final ReturnService returnService;
    private final CashService cashService;
    private final ExpenseService expenseService;
    private final FinanceService financeService;
    private final AnalyticsService analyticsService;
    private final SettingsService settingsService;
    private final UserManagementService userManagementService;
    private final AdminAuditService adminAuditService;
    private final BackupService backupService;
    private final UserSession session;
    private final ThemeManager themeManager;

    public AppContext(DatabaseManager database) {
        this.database = database;
        this.clock = Clock.systemDefaultZone();

        new MigrationRunner(database).migrate();

        this.settingsRepository = new AppSettingsRepository(database);
        this.outletId = settingsRepository.getInt("default_outlet_id", 1);
        this.userRepository = new UserRepository(database);
        this.loginHistoryRepository = new LoginHistoryRepository(database);
        this.auditRepository = new AuditRepository(database);
        this.dashboardRepository = new DashboardRepository(database);
        CategoryRepository categoryRepository = new CategoryRepository(database);
        UnitRepository unitRepository = new UnitRepository(database);
        UnitConversionRepository unitConversionRepository = new UnitConversionRepository(database);
        ProductRepository productRepository = new ProductRepository(database);
        SupplierRepository supplierRepository = new SupplierRepository(database);
        CustomerRepository customerRepository = new CustomerRepository(database);
        SaleRepository saleRepository = new SaleRepository(database);
        StockRepository stockRepository = new StockRepository(database);
        this.passwordHasher = new BCryptPasswordHasher();
        this.permissionService = new PermissionService();
        this.auditService = new AuditService(auditRepository);
        this.authService = new AuthService(userRepository, loginHistoryRepository,
                passwordHasher, auditService, permissionService, clock);
        OutletRepository outletRepository = new OutletRepository(database);
        BackupRepository backupRepository = new BackupRepository(database);
        this.settingsService = new SettingsService(settingsRepository, outletRepository,
                permissionService, auditService, outletId);
        this.userManagementService = new UserManagementService(userRepository, passwordHasher,
                permissionService, auditService);
        this.adminAuditService = new AdminAuditService(auditRepository, permissionService);
        this.backupService = new BackupService(database, backupRepository, permissionService,
                auditService, outletId);

        new DefaultUserSeeder(userRepository, settingsRepository, auditRepository, passwordHasher).seed();

        this.dashboardService = new DashboardService(dashboardRepository, permissionService, clock, outletId);
        this.categoryService = new CategoryService(
                categoryRepository, productRepository, permissionService, auditService, outletId);
        this.unitService = new UnitService(
                unitRepository, unitConversionRepository, permissionService, auditService);
        this.productService = new ProductService(
                database, productRepository, categoryRepository, unitRepository,
                permissionService, auditService, outletId);
        this.supplierService = new SupplierService(
                supplierRepository, permissionService, auditService, outletId);
        this.customerService = new CustomerService(
                customerRepository, permissionService, auditService, outletId);
        this.saleService = new SaleService(database, saleRepository, stockRepository,
                productRepository, customerRepository, settingsRepository, permissionService,
                auditService, clock, outletId);
        this.saleHoldService = new SaleHoldService(database, saleRepository, permissionService,
                auditService, clock, outletId);
        this.receiptService = new ReceiptService(saleRepository, userRepository, customerRepository,
                settingsRepository, permissionService);
        PurchaseRepository purchaseRepository = new PurchaseRepository(database);
        InventoryRepository inventoryRepository = new InventoryRepository(database);
        ReturnRepository returnRepository = new ReturnRepository(database);
        CashRepository cashRepository = new CashRepository(database);
        ExpenseRepository expenseRepository = new ExpenseRepository(database);
        FinanceRepository financeRepository = new FinanceRepository(database, expenseRepository);
        this.purchaseService = new PurchaseService(database, purchaseRepository, stockRepository,
                supplierRepository, productRepository, permissionService, auditService, clock, outletId);
        this.inventoryService = new InventoryService(database, inventoryRepository, stockRepository,
                productRepository, settingsRepository, permissionService, auditService, clock, outletId);
        this.returnService = new ReturnService(database, returnRepository, saleRepository,
                stockRepository, settingsRepository, cashRepository, permissionService,
                auditService, clock, outletId);
        this.cashService = new CashService(database, cashRepository, permissionService,
                auditService, clock, outletId);
        this.expenseService = new ExpenseService(database, expenseRepository, cashRepository,
                permissionService, auditService, outletId);
        this.financeService = new FinanceService(financeRepository, permissionService,
                auditService, outletId);
        this.analyticsService = new AnalyticsService(
                new AnalyticsRepository(database), permissionService, auditService, outletId);
        this.session = new UserSession();
        this.themeManager = new ThemeManager(settingsRepository);
        this.themeManager.setOnChangeListener(theme ->
                auditService.recordSystem("THEME_CHANGED", "settings", Map.of("theme", theme)));
    }

    public DatabaseManager database() {
        return database;
    }

    public Clock clock() {
        return clock;
    }

    public AppSettingsRepository settings() {
        return settingsRepository;
    }

    public UserRepository users() {
        return userRepository;
    }

    public LoginHistoryRepository loginHistory() {
        return loginHistoryRepository;
    }

    public AuditRepository auditRepository() {
        return auditRepository;
    }

    public DashboardRepository dashboardRepository() {
        return dashboardRepository;
    }

    public PasswordHasher passwordHasher() {
        return passwordHasher;
    }

    public PermissionService permissions() {
        return permissionService;
    }

    public AuditService audit() {
        return auditService;
    }

    public AuthService auth() {
        return authService;
    }

    public DashboardService dashboards() {
        return dashboardService;
    }

    public UserSession session() {
        return session;
    }

    public ThemeManager theme() {
        return themeManager;
    }

    public CategoryService categories() {
        return categoryService;
    }

    public UnitService units() {
        return unitService;
    }

    public ProductService products() {
        return productService;
    }

    public SupplierService suppliers() {
        return supplierService;
    }

    public CustomerService customers() {
        return customerService;
    }

    public SaleService sales() {
        return saleService;
    }

    public SaleHoldService saleHolds() {
        return saleHoldService;
    }

    public ReceiptService receipts() {
        return receiptService;
    }

    public PurchaseService purchases() {
        return purchaseService;
    }

    public InventoryService inventory() {
        return inventoryService;
    }

    public ReturnService returns() {
        return returnService;
    }

    public CashService cash() {
        return cashService;
    }

    public ExpenseService expenses() {
        return expenseService;
    }

    public FinanceService finance() {
        return financeService;
    }

    public AnalyticsService analytics() {
        return analyticsService;
    }

    public SettingsService settingsService() {
        return settingsService;
    }

    public UserManagementService userManagement() {
        return userManagementService;
    }

    public AdminAuditService auditAdmin() {
        return adminAuditService;
    }

    public BackupService backups() {
        return backupService;
    }

    public long outletId() {
        return outletId;
    }

    public int idleMinutes() {
        return settingsRepository.getInt("idle_minutes", 15);
    }

    public String storeName() {
        return settingsRepository.get("store_name", "UMKM SmartPOS");
    }
}
