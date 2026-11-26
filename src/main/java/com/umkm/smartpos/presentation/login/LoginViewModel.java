package com.umkm.smartpos.presentation.login;

import com.umkm.smartpos.app.AppContext;
import com.umkm.smartpos.business.auth.AuthService;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;

/** Logika layar login. Controller hanya mengikat field dan event. */
public final class LoginViewModel {

    private final AppContext context;
    private final StringProperty username = new SimpleStringProperty();
    private final StringProperty password = new SimpleStringProperty();
    private final StringProperty message = new SimpleStringProperty();
    private final StringProperty storeName = new SimpleStringProperty();
    private final BooleanProperty busy = new SimpleBooleanProperty(false);
    private final BooleanProperty rememberUsername = new SimpleBooleanProperty(true);
    private final BooleanProperty passwordVisible = new SimpleBooleanProperty(false);
    private final ObjectProperty<AuthenticatedUser> pendingUser = new SimpleObjectProperty<>();

    private Runnable loginSuccessCallback = () -> { };
    private long pendingHistoryId = -1L;

    public LoginViewModel(AppContext context) {
        this.context = context;
        this.storeName.set(context.storeName());
        if (context.settings().getBoolean("remember_username", true)) {
            this.username.set(context.settings().get("last_username", ""));
        }
    }

    public void login() {
        if (busy.get()) {
            return;
        }
        busy.set(true);
        message.set("");
        try {
            AuthService.LoginResult result = context.auth().login(username.get(), password.get());
            if (!result.success()) {
                message.set(result.message());
                return;
            }
            clearPassword();
            pendingHistoryId = result.historyId();
            if (result.user().user().mustChangePassword()) {
                pendingUser.set(result.user());
                message.set("Password bawaan harus diganti sebelum melanjutkan.");
            } else {
                finishLogin(result.user());
            }
        } catch (RuntimeException e) {
            message.set("Login gagal: " + e.getMessage());
        } finally {
            busy.set(false);
        }
    }

    public void changePasswordAndContinue(String oldPassword, String newPassword, String confirmation) {
        AuthenticatedUser pending = pendingUser.get();
        if (pending == null) {
            message.set("Sesi ganti password tidak valid. Silakan login ulang.");
            return;
        }
        if (newPassword == null || !newPassword.equals(confirmation)) {
            message.set("Konfirmasi password baru tidak sama.");
            return;
        }
        try {
            AuthenticatedUser refreshed = context.auth().changePassword(pending, oldPassword, newPassword);
            pendingUser.set(null);
            finishLogin(refreshed);
        } catch (RuntimeException e) {
            message.set(e.getMessage() == null ? "Gagal mengganti password." : e.getMessage());
        }
    }

    public void cancelPasswordChange() {
        AuthenticatedUser pending = pendingUser.get();
        if (pending != null) {
            context.auth().logout(pending, pendingHistoryId, "CANCELLED_PASSWORD_CHANGE");
        }
        pendingUser.set(null);
        pendingHistoryId = -1L;
        clearPassword();
        message.set("Login dibatalkan. Silakan login kembali.");
    }

    private void finishLogin(AuthenticatedUser user) {
        context.session().login(user, pendingHistoryId);
        pendingHistoryId = -1L;
        context.settings().set("last_username", username.get());
        context.settings().set("remember_username", String.valueOf(rememberUsername.get()));
        loginSuccessCallback.run();
    }

    private void clearPassword() {
        password.set("");
    }

    public void setOnLoginSuccess(Runnable callback) {
        this.loginSuccessCallback = callback == null ? () -> { } : callback;
    }

    public StringProperty usernameProperty() {
        return username;
    }

    public StringProperty passwordProperty() {
        return password;
    }

    public StringProperty messageProperty() {
        return message;
    }

    public StringProperty storeNameProperty() {
        return storeName;
    }

    public BooleanProperty busyProperty() {
        return busy;
    }

    public BooleanProperty rememberUsernameProperty() {
        return rememberUsername;
    }

    public BooleanProperty passwordVisibleProperty() {
        return passwordVisible;
    }

    public ObjectProperty<AuthenticatedUser> pendingUserProperty() {
        return pendingUser;
    }
}
