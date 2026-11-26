package com.umkm.smartpos.presentation.admin;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.domain.model.BackupRecord;
import com.umkm.smartpos.domain.model.RoleRow;
import com.umkm.smartpos.domain.model.SettingItem;
import com.umkm.smartpos.domain.model.UserRow;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.scene.control.Button;
import javafx.scene.control.Label;

import java.util.LinkedHashMap;
import java.util.Map;

/** Mengikat layar administrasi ke ViewModel tanpa logika bisnis di UI. */
public final class AdminController {

    private final AppContext context;
    private final AdminViewModel viewModel;
    private final AdminView view;

    public AdminController(AppContext context, AdminViewModel viewModel, AdminView view) {
        this.context = context;
        this.viewModel = viewModel;
        this.view = view;
    }

    public void bind() {
        for (Button button : view.refreshButtons) {
            button.setOnAction(event -> viewModel.refresh());
        }
        for (Label label : view.statusLabels) {
            label.textProperty().bind(viewModel.statusProperty());
        }
        for (Label label : view.errorLabels) {
            label.textProperty().bind(viewModel.errorProperty());
        }

        view.settingTable.setItems(viewModel.settings());
        viewModel.settings().addListener((ListChangeListener<SettingItem>) change -> syncSettingFields());
        syncSettingFields();
        view.saveSettingsButton.setOnAction(event -> {
            Map<String, String> values = new LinkedHashMap<>();
            values.put("store_name", view.storeNameField.getText());
            values.put("store_address", view.storeAddressField.getText());
            values.put("store_phone", view.storePhoneField.getText());
            values.put("store_email", view.storeEmailField.getText());
            values.put("idle_minutes", view.idleField.getText());
            values.put("tax_rate", view.taxField.getText());
            values.put("receipt_paper", view.receiptCombo.getValue());
            values.put("allow_negative_stock", view.negativeStockCombo.getValue());
            values.put("invoice_format", view.invoiceField.getText());
            values.put("rounding_nearest", view.roundingField.getText());
            viewModel.saveSettings(values);
        });
        view.saveSettingsButton.disableProperty().bind(viewModel.canEditSettingsProperty().not());

        view.userTable.setItems(viewModel.users());
        view.roleCombo.setItems(FXCollections.observableArrayList());
        viewModel.roles().addListener((ListChangeListener<RoleRow>) change -> syncRoles());
        syncRoles();
        view.createUserButton.setOnAction(event -> viewModel.createUser(
                view.usernameField.getText(), view.fullNameField.getText(),
                view.passwordField.getText(), view.roleCombo.getValue()));
        view.toggleUserButton.setOnAction(event -> {
            UserRow selected = view.userTable.getSelectionModel().getSelectedItem();
            if (selected != null) {
                viewModel.setUserActive(selected.id(), !selected.active());
            }
        });
        view.changeRoleButton.setOnAction(event -> {
            UserRow selected = view.userTable.getSelectionModel().getSelectedItem();
            if (selected != null) {
                viewModel.changeRole(selected.id(), view.roleCombo.getValue());
            }
        });
        view.resetUserPasswordButton.setOnAction(event -> {
            UserRow selected = view.userTable.getSelectionModel().getSelectedItem();
            if (selected != null) {
                viewModel.resetPassword(selected.id(), view.resetPasswordField.getText());
            }
        });
        view.createUserButton.disableProperty().bind(viewModel.canManageUsersProperty().not());
        view.toggleUserButton.disableProperty().bind(viewModel.canManageUsersProperty().not());
        view.changeRoleButton.disableProperty().bind(viewModel.canManageUsersProperty().not());
        view.resetUserPasswordButton.disableProperty().bind(viewModel.canManageUsersProperty().not());

        view.auditTable.setItems(viewModel.auditRows());
        view.searchAuditButton.setOnAction(event -> viewModel.searchAudit(
                view.auditFromField.getText(), view.auditToField.getText(),
                view.auditUsernameField.getText(), view.auditActionField.getText()));
        view.searchAuditButton.disableProperty().bind(viewModel.canViewAuditProperty().not());

        view.backupTable.setItems(viewModel.backups());
        view.verificationLabel.textProperty().bind(viewModel.verificationProperty());
        view.createBackupButton.setOnAction(event -> viewModel.createBackup());
        view.verifyBackupButton.setOnAction(event -> viewModel.verifyBackup(view.backupPathField.getText()));
        view.stageRestoreButton.setOnAction(event -> viewModel.stageRestore(view.backupPathField.getText()));
        view.createBackupButton.disableProperty().bind(viewModel.canRunBackupProperty().not());
        view.verifyBackupButton.disableProperty().bind(viewModel.canRunBackupProperty().not());
        view.stageRestoreButton.disableProperty().bind(viewModel.canRunBackupProperty().not());
        viewModel.backups().addListener((ListChangeListener<BackupRecord>) change -> syncBackupPath());
        syncBackupPath();
    }

    private void syncSettingFields() {
        Map<String, String> values = viewModel.settingValues();
        view.storeNameField.setText(values.getOrDefault("store_name", ""));
        view.storeAddressField.setText(values.getOrDefault("store_address", ""));
        view.storePhoneField.setText(values.getOrDefault("store_phone", ""));
        view.storeEmailField.setText(values.getOrDefault("store_email", ""));
        view.idleField.setText(values.getOrDefault("idle_minutes", "15"));
        view.taxField.setText(values.getOrDefault("tax_rate", "0"));
        view.receiptCombo.setValue(values.getOrDefault("receipt_paper", "80"));
        view.negativeStockCombo.setValue(normalizeFlag(values.getOrDefault("allow_negative_stock", "0")));
        view.invoiceField.setText(values.getOrDefault("invoice_format", "INV/{yyyyMMdd}/{seq}"));
        view.roundingField.setText(values.getOrDefault("rounding_nearest", "0"));
    }

    private void syncRoles() {
        view.roleCombo.setItems(FXCollections.observableArrayList(
                viewModel.roles().stream().map(RoleRow::code).toList()));
        if (view.roleCombo.getValue() == null && !view.roleCombo.getItems().isEmpty()) {
            view.roleCombo.setValue(view.roleCombo.getItems().get(0));
        }
    }

    private void syncBackupPath() {
        if (!viewModel.backups().isEmpty() && view.backupPathField.getText().isBlank()) {
            view.backupPathField.setText(viewModel.backups().get(0).path());
        }
    }

    private static String normalizeFlag(String value) {
        return "true".equalsIgnoreCase(value) || "1".equals(value) ? "1" : "0";
    }
}
