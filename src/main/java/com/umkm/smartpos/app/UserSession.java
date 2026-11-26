package com.umkm.smartpos.app;

import com.umkm.smartpos.domain.model.AuthenticatedUser;
import javafx.beans.property.LongProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleObjectProperty;

/** Sesi pengguna aktif. Tidak disimpan permanen di database. */
public final class UserSession {

    private final ObjectProperty<AuthenticatedUser> currentUser = new SimpleObjectProperty<>();
    private final LongProperty loginHistoryId = new SimpleLongProperty(-1L);
    private volatile long lastActivityMillis = System.currentTimeMillis();

    public void login(AuthenticatedUser user, long historyId) {
        currentUser.set(user);
        loginHistoryId.set(historyId);
        touch();
    }

    public LogoutInfo logout() {
        AuthenticatedUser user = currentUser.get();
        long historyId = loginHistoryId.get();
        currentUser.set(null);
        loginHistoryId.set(-1L);
        lastActivityMillis = System.currentTimeMillis();
        return new LogoutInfo(user, historyId);
    }

    public boolean isLoggedIn() {
        return currentUser.get() != null;
    }

    public AuthenticatedUser user() {
        return currentUser.get();
    }

    public long historyId() {
        return loginHistoryId.get();
    }

    public void touch() {
        lastActivityMillis = System.currentTimeMillis();
    }

    public long idleMillis() {
        return System.currentTimeMillis() - lastActivityMillis;
    }

    public ObjectProperty<AuthenticatedUser> currentUserProperty() {
        return currentUser;
    }

    public record LogoutInfo(AuthenticatedUser user, long historyId) {
    }
}
