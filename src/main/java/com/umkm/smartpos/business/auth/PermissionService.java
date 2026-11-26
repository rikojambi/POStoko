package com.umkm.smartpos.business.auth;

import com.umkm.smartpos.domain.model.AuthenticatedUser;

import java.util.Arrays;

/** Satu-satunya tempat pengecekan hak akses di layer bisnis. */
public final class PermissionService {

    public boolean has(AuthenticatedUser user, String permissionCode) {
        return user != null && user.hasPermission(permissionCode);
    }

    public boolean hasAny(AuthenticatedUser user, String... permissionCodes) {
        if (user == null || permissionCodes == null) {
            return false;
        }
        return Arrays.stream(permissionCodes).anyMatch(user::hasPermission);
    }

    public void require(AuthenticatedUser user, String permissionCode) {
        if (!has(user, permissionCode)) {
            throw new AccessDeniedException("Akses ditolak: dibutuhkan permission " + permissionCode);
        }
    }

    public void requireAny(AuthenticatedUser user, String... permissionCodes) {
        if (!hasAny(user, permissionCodes)) {
            String daftar = permissionCodes == null ? "-" : String.join(", ", permissionCodes);
            throw new AccessDeniedException("Akses ditolak: dibutuhkan salah satu permission " + daftar);
        }
    }
}
