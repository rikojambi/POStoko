package com.umkm.smartpos.presentation.shell;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.app.SceneRouter;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.presentation.common.IconFactory;
import com.umkm.smartpos.presentation.common.UiConstants;
import com.umkm.smartpos.presentation.admin.AdminView;
import com.umkm.smartpos.presentation.analytics.AnalyticsView;
import com.umkm.smartpos.presentation.dashboard.DashboardView;
import com.umkm.smartpos.presentation.finance.FinanceView;
import com.umkm.smartpos.presentation.inventory.InventoryView;
import com.umkm.smartpos.presentation.master.customer.CustomerView;
import com.umkm.smartpos.presentation.master.MasterDataView;
import com.umkm.smartpos.presentation.pos.PosView;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Shell utama setelah login: sidebar + topbar + area konten. */
public final class MainShellView {

    private final AppContext context;
    private final SceneRouter router;
    private final BorderPane root = new BorderPane();

    final Button themeButton = new Button();
    final Button logoutButton = new Button("Keluar");
    final Label storeLabel = new Label();
    final Label userLabel = new Label();
    final Label roleLabel = new Label();
    final StackPane contentArea = new StackPane();

    private final Button dashboardButton = new Button("Dashboard", IconFactory.home(18));
    private final Button posButton = new Button("Kasir", IconFactory.cart(18));
    private final Button inventoryButton = new Button("Inventori", IconFactory.box(18));
    private final Button financeButton = new Button("Keuangan", IconFactory.coin(18));
    private final Button analyticsButton = new Button("Analitik", IconFactory.chart(18));
    private final Button masterButton = new Button("Master Data", IconFactory.box(18));
    private final Button customerButton = new Button("Pelanggan", IconFactory.users(18));
    private final Button settingsButton = new Button("Pengaturan", IconFactory.settings(18));

    public MainShellView(AppContext context, SceneRouter router) {
        this.context = context;
        this.router = router;
        build();
        new MainShellController(context, router, this).bind();
    }

    private void build() {
        root.getStyleClass().add("app-shell");
        root.setLeft(sidebar());
        root.setTop(topBar());
        root.setCenter(contentArea);
        contentArea.getStyleClass().add("content-area");
        showDashboard();
    }

    private Parent sidebar() {
        VBox sidebar = new VBox(6);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(UiConstants.SIDEBAR_WIDTH);
        sidebar.setMinWidth(UiConstants.SIDEBAR_WIDTH);
        sidebar.setPadding(new Insets(18, 12, 16, 12));

        Label logo = new Label("S");
        logo.getStyleClass().add("sidebar-logo");
        Label brand = new Label("SmartPOS");
        brand.getStyleClass().add("sidebar-brand");
        HBox brandRow = new HBox(10, logo, brand);
        brandRow.setAlignment(Pos.CENTER_LEFT);
        brandRow.setPadding(new Insets(0, 10, 14, 10));

        AuthenticatedUser user = context.session().user();
        boolean canMaster = context.permissions().hasAny(user,
                PermissionCode.PRODUCT_CREATE, PermissionCode.PRODUCT_EDIT,
                PermissionCode.PRODUCT_DELETE, PermissionCode.CATEGORY_MANAGE,
                PermissionCode.SUPPLIER_MANAGE);
        boolean canCustomer = context.permissions().has(user, PermissionCode.CUSTOMER_VIEW);
        boolean canPos = context.permissions().hasAny(user,
                PermissionCode.POS_ACCESS, PermissionCode.SALE_CREATE);
        boolean canInventory = context.permissions().hasAny(user,
                PermissionCode.STOCK_VIEW, PermissionCode.STOCK_EDIT, PermissionCode.STOCK_OPNAME,
                PermissionCode.PURCHASE_VIEW, PermissionCode.PURCHASE_EDIT,
                PermissionCode.RETURN_VIEW, PermissionCode.RETURN_CREATE,
                PermissionCode.RETURN_APPROVE);

        boolean canFinance = context.permissions().hasAny(user,
                PermissionCode.CASH_VIEW, PermissionCode.CASH_SHIFT,
                PermissionCode.EXPENSE_MANAGE, PermissionCode.REPORT_SALES_VIEW,
                PermissionCode.REPORT_PROFIT_VIEW);

        boolean canAnalytics = context.permissions().has(user, PermissionCode.ANALYTICS_VIEW);
        boolean canAdmin = context.permissions().hasAny(user,
                PermissionCode.SETTINGS_VIEW, PermissionCode.SETTINGS_EDIT,
                PermissionCode.USER_MANAGE, PermissionCode.AUDIT_VIEW, PermissionCode.BACKUP_RUN);

        settingsButton.setOnAction(event -> showSettings());
        settingsButton.setDisable(!canAdmin);
        settingsButton.setTooltip(new Tooltip(canAdmin
                ? "Pengaturan toko, pengguna, audit, dan cadangan"
                : "Akses pengaturan tidak tersedia untuk akun ini"));

        analyticsButton.setOnAction(event -> showAnalytics());
        analyticsButton.setDisable(!canAnalytics);
        analyticsButton.setTooltip(new Tooltip(canAnalytics
                ? "Tren penjualan, produk terlaris, dan rekomendasi"
                : "Akses analitik tidak tersedia untuk akun ini"));

        financeButton.setOnAction(event -> showFinance());
        financeButton.setDisable(!canFinance);
        financeButton.setTooltip(new Tooltip(canFinance
                ? "Kas, shift, pengeluaran, dan laporan keuangan"
                : "Akses keuangan tidak tersedia untuk akun ini"));

        inventoryButton.setOnAction(event -> showInventory());
        inventoryButton.setDisable(!canInventory);
        inventoryButton.setTooltip(new Tooltip(canInventory
                ? "Stok, pembelian, opname, dan retur"
                : "Akses inventori tidak tersedia untuk akun ini"));

        posButton.setOnAction(event -> showPos());
        posButton.setDisable(!canPos);
        posButton.setTooltip(new Tooltip(canPos
                ? "Transaksi kasir dan riwayat penjualan"
                : "Akses kasir tidak tersedia untuk akun ini"));

        masterButton.setOnAction(event -> showMasterData());
        masterButton.setDisable(!canMaster);
        masterButton.setTooltip(new Tooltip(canMaster
                ? "Produk, kategori, satuan, dan supplier"
                : "Akses master data tidak tersedia untuk akun ini"));

        customerButton.setOnAction(event -> showCustomers());
        customerButton.setDisable(!canCustomer);
        customerButton.setTooltip(new Tooltip(canCustomer
                ? "Data pelanggan"
                : "Akses data pelanggan tidak tersedia untuk akun ini"));

        VBox menu = new VBox(4);
        menu.getChildren().addAll(
                navigationItem(dashboardButton),
                navigationItem(posButton),
                navigationItem(inventoryButton),
                navigationItem(financeButton),
                navigationItem(analyticsButton),
                navigationItem(masterButton),
                navigationItem(customerButton),
                navigationItem(settingsButton));

        Separator separator = new Separator();
        separator.getStyleClass().add("sidebar-separator");
        VBox footer = new VBox(4);
        footer.setPadding(new Insets(10));
        footer.getChildren().addAll(new Label("Versi 1.0 — Tahap 8"),
                new Label("Modul mengikuti hak akses"));
        footer.getStyleClass().add("sidebar-footer");

        VBox spacer = new VBox();
        VBox.setVgrow(spacer, Priority.ALWAYS);

        sidebar.getChildren().addAll(brandRow, menu, spacer, separator, footer);
        return sidebar;
    }

    private Button navigationItem(Button button) {
        button.getStyleClass().add("sidebar-item");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER_LEFT);
        return button;
    }

    private Parent topBar() {
        HBox topBar = new HBox(14);
        topBar.getStyleClass().add("topbar");
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.setPadding(new Insets(0, 20, 0, 22));
        topBar.setMinHeight(UiConstants.TOPBAR_HEIGHT);

        storeLabel.getStyleClass().add("topbar-store");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        VBox userBox = new VBox(0);
        userLabel.getStyleClass().add("topbar-user");
        roleLabel.getStyleClass().add("topbar-role");
        AuthenticatedUser user = context.session().user();
        userLabel.setText(user == null ? "-" : user.displayName());
        roleLabel.setText(user == null ? "-" : String.join(", ", user.roles()));
        userBox.getChildren().addAll(userLabel, roleLabel);

        themeButton.setGraphic(IconFactory.moon(18));
        themeButton.getStyleClass().add("icon-button");
        themeButton.setTooltip(new Tooltip("Ganti tema"));

        logoutButton.getStyleClass().add("secondaryButton");
        logoutButton.setGraphic(IconFactory.logout(16));

        topBar.getChildren().addAll(storeLabel, spacer, userBox, themeButton, logoutButton);
        return topBar;
    }

    public void showDashboard() {
        setActive(dashboardButton);
        contentArea.getChildren().setAll(new DashboardView(context).root());
    }

    public void showPos() {
        setActive(posButton);
        contentArea.getChildren().setAll(new PosView(context).root());
    }

    public void showInventory() {
        setActive(inventoryButton);
        contentArea.getChildren().setAll(new InventoryView(context).root());
    }

    public void showFinance() {
        setActive(financeButton);
        contentArea.getChildren().setAll(new FinanceView(context).root());
    }

    public void showAnalytics() {
        setActive(analyticsButton);
        contentArea.getChildren().setAll(new AnalyticsView(context).root());
    }

    public void showSettings() {
        setActive(settingsButton);
        contentArea.getChildren().setAll(new AdminView(context).root());
    }

    public void showMasterData() {
        setActive(masterButton);
        contentArea.getChildren().setAll(new MasterDataView(context).root());
    }

    public void showCustomers() {
        setActive(customerButton);
        contentArea.getChildren().setAll(new CustomerView(context).root());
    }

    private void setActive(Button active) {
        for (Button button : new Button[]{dashboardButton, posButton, inventoryButton,
                financeButton, analyticsButton, masterButton, customerButton, settingsButton}) {
            button.getStyleClass().remove("sidebar-item-active");
        }
        active.getStyleClass().add("sidebar-item-active");
    }

    public Parent root() {
        return root;
    }

    public AppContext context() {
        return context;
    }
}
