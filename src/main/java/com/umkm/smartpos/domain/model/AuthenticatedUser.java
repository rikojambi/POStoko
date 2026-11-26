package com.umkm.smartpos.domain.model;

import java.util.Set;

/** Hasil login yang disimpan dalam sesi aplikasi. */
public record AuthenticatedUser(User user, Set<String> roles, Set<String> permissions) {

    public boolean hasPermission(String code) {
        return permissions.contains(code);
    }

    public String displayName() {
        return user.fullName() == null || user.fullName().isBlank() ? user.username() : user.fullName();
    }
}
