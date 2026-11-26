package com.umkm.smartpos.presentation.admin;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuditLogRow;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.BackupRecord;
import com.umkm.smartpos.domain.model.RoleRow;
import com.umkm.smartpos.domain.model.SettingItem;
import com.umkm.smartpos.domain.model.UserRow;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** State layar administrasi: pengaturan, pengguna, audit, dan cadangan. */
public final class AdminViewModel {

    private final AppContext context;
    private final AuthenticatedUser user;

    private final ObservableList<SettingItem> settings = FXCollections.observableArrayList();
    private final ObservableList<UserRow> users = FXCollections.observableArrayList();
    private final ObservableList<RoleRow> roles = FXCollections.observableArrayList();
    private final ObservableList<AuditLogRow> auditRows = FXCollections.observableArrayList();
    private final ObservableList<BackupRecord> backups = FXCollections.observableArrayList();

    private final StringProperty status = new SimpleStringProperty();
    private final StringProperty error = new SimpleStringProperty();
    private final StringProperty verification = new SimpleStringProperty(
            "Periksa cadangan sebelum memulihkan.");

    private final BooleanProperty canViewSettings = new SimpleBooleanProperty();
    private final BooleanProperty canEditSettings = new SimpleBooleanProperty();
    private final BooleanProperty canManageUsers = new SimpleBooleanProperty();
    private final BooleanProperty canViewAudit = new SimpleBooleanProperty();
    private final BooleanProperty canRunBackup = new SimpleBooleanProperty();

    public AdminViewModel(AppContext context) {
        this.context = context;
        this.user = context.session().user();
        canViewSettings.set(context.permissions().hasAny(user,
                PermissionCode.SETTINGS_VIEW, PermissionCode.SETTINGS_EDIT));
        canEditSettings.set(context.permissions().has(user, PermissionCode.SETTINGS_EDIT));
        canManageUsers.set(context.permissions().has(user, PermissionCode.USER_MANAGE));
        canViewAudit.set(context.permissions().has(user, PermissionCode.AUDIT_VIEW));
        canRunBackup.set(context.permissions().has(user, PermissionCode.BACKUP_RUN));
        refresh();
    }

    public void refresh() {
        error.set("");
        if (canViewSettings.get()) {
            run(() -> settings.setAll(context.settingsService().items(user)),
                    "Gagal memuat pengaturan.");
        }
        if (canManageUsers.get()) {
            run(() -> {
                users.setAll(context.userManagement().list(user));
                roles.setAll(context.userManagement().roles(user));
            }, "Gagal memuat pengguna.");
        }
        if (canViewAudit.get()) {
            String today = LocalDate.now().format(com.umkm.smartpos.util.DateTimeUtil.DISPLAY_DATE);
            run(() -> auditRows.setAll(context.auditAdmin().search(user, today, today, "", "", 200)),
                    "Gagal memuat audit hari ini.");
        }
        if (canRunBackup.get()) {
            run(() -> backups.setAll(context.backups().history(user)),
                    "Gagal memuat riwayat cadangan.");
        }
        status.set("Data administrasi dimuat ulang");
    }

    public Map<String, String> settingValues() {
        Map<String, String> values = new LinkedHashMap<>();
        for (SettingItem item : settings) {
            values.put(item.key(), item.value() == null ? "" : item.value());
        }
        return values;
    }

    public void saveSettings(Map<String, String> values) {
        run(() -> {
            context.settingsService().update(user, values);
            settings.setAll(context.settingsService().items(user));
            status.set("Pengaturan tersimpan");
        }, "Gagal menyimpan pengaturan.");
    }

    public void createUser(String username, String fullName, String password, String roleCode) {
        run(() -> {
            long id = context.userManagement().create(user, username, fullName, password, roleCode);
            users.setAll(context.userManagement().list(user));
            status.set("Pengguna #" + id + " dibuat");
        }, "Gagal membuat pengguna.");
    }

    public void setUserActive(long userId, boolean active) {
        run(() -> {
            context.userManagement().setActive(user, userId, active);
            users.setAll(context.userManagement().list(user));
            status.set(active ? "Pengguna diaktifkan" : "Pengguna dinonaktifkan");
        }, "Gagal mengubah status pengguna.");
    }

    public void changeRole(long userId, String roleCode) {
        run(() -> {
            context.userManagement().changeRole(user, userId, roleCode);
            users.setAll(context.userManagement().list(user));
            status.set("Role pengguna diperbarui");
        }, "Gagal mengganti role pengguna.");
    }

    public void resetPassword(long userId, String newPassword) {
        run(() -> {
            context.userManagement().resetPassword(user, userId, newPassword);
            users.setAll(context.userManagement().list(user));
            status.set("Password direset; harus diganti saat login");
        }, "Gagal mereset password.");
    }

    public void searchAudit(String fromDate, String toDate, String usernameText, String actionText) {
        run(() -> {
            auditRows.setAll(context.auditAdmin().search(user, fromDate, toDate,
                    usernameText, actionText, 200));
            status.set("Audit ditemukan: " + auditRows.size() + " entri");
        }, "Gagal mencari audit.");
    }

    public void createBackup() {
        run(() -> {
            BackupRecord record = context.backups().create(user);
            backups.setAll(context.backups().history(user));
            status.set("Cadangan dibuat: " + record.path());
            verification.set("Cadangan baru terverifikasi SHA-256. Gunakan path ini untuk pemulihan.");
        }, "Gagal membuat cadangan.");
    }

    public void verifyBackup(String path) {
        run(() -> {
            var result = context.backups().verify(user, path);
            verification.set(result.message() + " | Checksum: " + result.checksum()
                    + " | Integritas: " + result.integrity());
        }, "Gagal memverifikasi cadangan.");
    }

    public void stageRestore(String path) {
        run(() -> {
            context.backups().stageRestore(user, path);
            verification.set("Cadangan terverifikasi. Restart aplikasi untuk menerapkan pemulihan.");
            status.set("Pemulihan disiapkan; diperlukan restart aplikasi");
        }, "Gagal menyiapkan pemulihan.");
    }

    public ObservableList<SettingItem> settings() {
        return settings;
    }

    public ObservableList<UserRow> users() {
        return users;
    }

    public ObservableList<RoleRow> roles() {
        return roles;
    }

    public ObservableList<AuditLogRow> auditRows() {
        return auditRows;
    }

    public ObservableList<BackupRecord> backups() {
        return backups;
    }

    public StringProperty statusProperty() {
        return status;
    }

    public StringProperty errorProperty() {
        return error;
    }

    public StringProperty verificationProperty() {
        return verification;
    }

    public BooleanProperty canViewSettingsProperty() {
        return canViewSettings;
    }

    public BooleanProperty canEditSettingsProperty() {
        return canEditSettings;
    }

    public BooleanProperty canManageUsersProperty() {
        return canManageUsers;
    }

    public BooleanProperty canViewAuditProperty() {
        return canViewAudit;
    }

    public BooleanProperty canRunBackupProperty() {
        return canRunBackup;
    }

    private void run(Runnable action, String fallbackMessage) {
        try {
            action.run();
        } catch (RuntimeException e) {
            String message = e.getMessage();
            error.set(message == null || message.isBlank() ? fallbackMessage : message);
            status.set("");
        }
    }
}
