package com.umkm.smartpos.presentation.admin;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.AuditLogRow;
import com.umkm.smartpos.domain.model.BackupRecord;
import com.umkm.smartpos.domain.model.RoleRow;
import com.umkm.smartpos.domain.model.SettingItem;
import com.umkm.smartpos.domain.model.UserRow;
import com.umkm.smartpos.presentation.common.Forms;
import com.umkm.smartpos.presentation.common.TableColumns;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.LocalDate;
import java.util.List;

/** Modul administrasi: pengaturan, pengguna, audit, dan cadangan database. */
public final class AdminView {

    private final AppContext context;
    private final AdminViewModel viewModel;
    private final TabPane root = new TabPane();

    final List<Button> refreshButtons = new java.util.ArrayList<>();
    final List<Label> statusLabels = new java.util.ArrayList<>();
    final List<Label> errorLabels = new java.util.ArrayList<>();

    final TextField storeNameField = new TextField();
    final TextField storeAddressField = new TextField();
    final TextField storePhoneField = new TextField();
    final TextField storeEmailField = new TextField();
    final TextField idleField = new TextField("15");
    final TextField taxField = new TextField("0");
    final ComboBox<String> receiptCombo = new ComboBox<>();
    final ComboBox<String> negativeStockCombo = new ComboBox<>();
    final TextField invoiceField = new TextField();
    final TextField roundingField = new TextField("0");
    final Button saveSettingsButton = new Button("Simpan pengaturan");
    final TableView<SettingItem> settingTable = new TableView<>();

    final TableView<UserRow> userTable = new TableView<>();
    final TextField usernameField = new TextField();
    final TextField fullNameField = new TextField();
    final PasswordField passwordField = new PasswordField();
    final PasswordField resetPasswordField = new PasswordField();
    final ComboBox<String> roleCombo = new ComboBox<>();
    final Button createUserButton = new Button("Buat pengguna");
    final Button toggleUserButton = new Button("Aktif / nonaktif");
    final Button changeRoleButton = new Button("Ganti role");
    final Button resetUserPasswordButton = new Button("Reset password");

    final TextField auditFromField = new TextField();
    final TextField auditToField = new TextField(LocalDate.now()
            .format(com.umkm.smartpos.util.DateTimeUtil.DISPLAY_DATE));
    final TextField auditUsernameField = new TextField();
    final TextField auditActionField = new TextField();
    final Button searchAuditButton = new Button("Cari audit");
    final TableView<AuditLogRow> auditTable = new TableView<>();

    final TableView<BackupRecord> backupTable = new TableView<>();
    final TextField backupPathField = new TextField();
    final Button createBackupButton = new Button("Buat cadangan");
    final Button verifyBackupButton = new Button("Verifikasi");
    final Button stageRestoreButton = new Button("Siapkan pemulihan");
    final Label verificationLabel = new Label();

    public AdminView(AppContext context) {
        this.context = context;
        this.viewModel = new AdminViewModel(context);
        build();
        new AdminController(context, viewModel, this).bind();
    }

    private void build() {
        root.getStyleClass().add("master-tabs");
        root.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        root.getTabs().addAll(
                new Tab("Pengaturan", settingsTab()),
                new Tab("Pengguna", userTab()),
                new Tab("Audit", auditTab()),
                new Tab("Cadangan", backupTab()));
    }

    private Node settingsTab() {
        settingTable.getColumns().addAll(
                TableColumns.column("Kunci", SettingItem::key),
                TableColumns.column("Nilai", SettingItem::value),
                TableColumns.column("Keterangan", SettingItem::description));
        configureTable(settingTable, "Belum ada pengaturan.");

        receiptCombo.getItems().addAll("58", "80", "A4");
        negativeStockCombo.getItems().addAll("0", "1");
        styleControls(storeNameField, storeAddressField, storePhoneField, storeEmailField,
                idleField, taxField, receiptCombo, negativeStockCombo, invoiceField, roundingField);

        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Nama toko", storeNameField);
        Forms.add(form, 1, 0, "Telepon", storePhoneField);
        Forms.add(form, 0, 1, "Alamat", storeAddressField);
        Forms.add(form, 1, 1, "Email", storeEmailField);
        Forms.add(form, 0, 2, "Idle (menit)", idleField);
        Forms.add(form, 1, 2, "Pajak (%)", taxField);
        Forms.add(form, 0, 3, "Kertas struk", receiptCombo);
        Forms.add(form, 1, 3, "Stok negatif (0/1)", negativeStockCombo);
        Forms.add(form, 0, 4, "Format faktur", invoiceField);
        Forms.add(form, 1, 4, "Pembulatan (Rp)", roundingField);
        HBox buttons = new HBox(8, saveSettingsButton);

        VBox left = section("Profil & preferensi toko", form, buttons);
        VBox right = section("Seluruh pengaturan", settingTable);
        return screen("Pengaturan", left, right);
    }

    private Node userTab() {
        userTable.getColumns().addAll(
                TableColumns.column("Username", UserRow::username),
                TableColumns.column("Nama", UserRow::fullName),
                TableColumns.column("Role", UserRow::roles),
                TableColumns.column("Aktif", row -> row.active() ? "Ya" : "Tidak"),
                TableColumns.column("Login terakhir", UserRow::lastLoginAt));
        configureTable(userTable, "Belum ada pengguna.");

        styleControls(usernameField, fullNameField, passwordField, resetPasswordField, roleCombo);
        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        form.setVgap(4);
        Forms.add(form, 0, 0, "Username baru", usernameField);
        Forms.add(form, 1, 0, "Role", roleCombo);
        Forms.add(form, 0, 1, "Nama lengkap", fullNameField);
        Forms.add(form, 0, 2, "Password awal", passwordField);
        Forms.add(form, 1, 2, "Password reset", resetPasswordField);
        HBox buttons = new HBox(8, createUserButton, toggleUserButton,
                changeRoleButton, resetUserPasswordButton);

        VBox left = section("Daftar pengguna", userTable);
        VBox right = section("Manajemen pengguna", form, buttons);
        return screen("Pengguna", left, right);
    }

    private Node auditTab() {
        auditTable.getColumns().addAll(
                TableColumns.column("Waktu", AuditLogRow::time),
                TableColumns.column("Pengguna", AuditLogRow::username),
                TableColumns.column("Aksi", AuditLogRow::action),
                TableColumns.column("Modul", AuditLogRow::module),
                TableColumns.column("Entitas", AuditLogRow::entityType),
                TableColumns.column("Id", AuditLogRow::entityId),
                TableColumns.column("Detail", AuditLogRow::details));
        configureTable(auditTable, "Belum ada aktivitas pada periode ini.");

        styleControls(auditFromField, auditToField, auditUsernameField, auditActionField);
        GridPane filter = new GridPane();
        filter.getStyleClass().add("master-form-grid");
        filter.setHgap(12);
        Forms.add(filter, 0, 0, "Dari (DD/MM/YYYY)", auditFromField);
        Forms.add(filter, 1, 0, "Sampai (DD/MM/YYYY)", auditToField);
        Forms.add(filter, 0, 1, "Pengguna", auditUsernameField);
        Forms.add(filter, 1, 1, "Aksi", auditActionField);
        HBox buttons = new HBox(8, searchAuditButton);

        VBox left = section("Log audit", auditTable);
        VBox right = section("Filter audit", filter, buttons);
        return screen("Audit", left, right);
    }

    private Node backupTab() {
        backupTable.getColumns().addAll(
                TableColumns.column("Waktu", BackupRecord::finishedAt),
                TableColumns.column("Berkas", row -> PathName.of(row.path())),
                TableColumns.column("Ukuran", row -> String.valueOf(row.size())),
                TableColumns.column("Checksum", row -> row.checksum() == null ? "-" : row.checksum()),
                TableColumns.column("Status", BackupRecord::status),
                TableColumns.column("Keterangan", BackupRecord::message));
        configureTable(backupTable, "Belum ada cadangan. Buat cadangan pertama sekarang.");
        backupTable.setPrefHeight(240);

        verificationLabel.getStyleClass().add("master-status");
        verificationLabel.setWrapText(true);
        styleControls(backupPathField);
        GridPane form = new GridPane();
        form.getStyleClass().add("master-form-grid");
        form.setHgap(12);
        Forms.add(form, 0, 0, "Path cadangan", backupPathField);
        HBox buttons = new HBox(8, createBackupButton, verifyBackupButton, stageRestoreButton);

        VBox left = section("Riwayat cadangan", backupTable);
        VBox right = section("Buat & pulihkan cadangan", form, buttons,
                section("Hasil verifikasi", verificationLabel));
        return screen("Cadangan", left, right);
    }

    private BorderPane screen(String title, Node left, Node right) {
        BorderPane pane = new BorderPane();
        Label heading = new Label(title);
        heading.getStyleClass().add("page-title");
        Button refresh = new Button("Muat ulang");
        refresh.getStyleClass().add("secondaryButton");
        refreshButtons.add(refresh);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox toolbar = new HBox(10, heading, spacer, refresh);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(16, 18, 10, 18));
        toolbar.getStyleClass().add("master-toolbar");

        SplitPane split = new SplitPane(left, right);
        split.setDividerPositions(0.58);
        VBox.setVgrow(split, Priority.ALWAYS);
        HBox.setHgrow(split, Priority.ALWAYS);
        split.setPadding(new Insets(0, 12, 0, 12));

        Label status = Forms.statusLabel();
        Label error = Forms.errorLabel();
        statusLabels.add(status);
        errorLabels.add(error);
        HBox statusBar = new HBox(14, status, error);
        statusBar.getStyleClass().add("master-status-bar");
        statusBar.setPadding(new Insets(6, 20, 12, 20));
        HBox.setHgrow(status, Priority.ALWAYS);

        pane.setTop(toolbar);
        pane.setCenter(new VBox(split, statusBar));
        return pane;
    }

    private VBox section(String title, Node... children) {
        VBox box = new VBox(8);
        box.getChildren().add(new Label(title));
        box.getChildren().addAll(List.of(children));
        box.getStyleClass().add("master-form");
        box.setPadding(new Insets(10));
        return box;
    }

    private void configureTable(TableView<?> table, String placeholder) {
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        table.setPlaceholder(new Label(placeholder));
    }

    private void styleControls(Control... controls) {
        for (Control control : controls) {
            control.getStyleClass().add(control instanceof ComboBox ? "appChoiceBox" : "appTextField");
            control.setMaxWidth(Double.MAX_VALUE);
        }
    }

    public Parent root() {
        return root;
    }

    public AppContext context() {
        return context;
    }

    public AdminViewModel viewModel() {
        return viewModel;
    }

    private static final class PathName {
        private PathName() {
        }

        static String of(String path) {
            if (path == null || path.isBlank()) {
                return "-";
            }
            int slash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
            return slash < 0 ? path : path.substring(slash + 1);
        }
    }
}
