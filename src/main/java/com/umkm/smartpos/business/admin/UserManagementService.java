package com.umkm.smartpos.business.admin;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.RoleRow;
import com.umkm.smartpos.domain.model.UserRow;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Manajemen pengguna dan role; semua operasi memerlukan permission user.manage. */
public final class UserManagementService {

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_.-]{3,30}");

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final PermissionService permissions;
    private final AuditService audit;

    public UserManagementService(UserRepository users, PasswordHasher hasher,
                                 PermissionService permissions, AuditService audit) {
        this.users = users;
        this.hasher = hasher;
        this.permissions = permissions;
        this.audit = audit;
    }

    public List<UserRow> list(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.USER_MANAGE);
        return users.listAll();
    }

    public List<RoleRow> roles(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.USER_MANAGE);
        return users.roles();
    }

    public long create(AuthenticatedUser user, String username, String fullName,
                       String password, String roleCode) {
        permissions.require(user, PermissionCode.USER_MANAGE);
        String name = username == null ? "" : username.trim();
        String displayName = fullName == null ? "" : fullName.trim();
        String role = roleCode == null ? "" : roleCode.trim();
        if (!USERNAME.matcher(name).matches()) {
            throw new IllegalArgumentException(
                    "Username harus 3–30 karakter huruf, angka, titik, strip, atau garis bawah.");
        }
        if (displayName.length() < 2 || displayName.length() > 100) {
            throw new IllegalArgumentException("Nama lengkap wajib 2 sampai 100 karakter.");
        }
        requirePassword(password);
        if (users.findByUsername(name).isPresent()) {
            throw new IllegalArgumentException("Username sudah digunakan: " + name);
        }
        if (!users.roleExists(role)) {
            throw new IllegalArgumentException("Role tidak ditemukan: " + role);
        }
        long id = users.create(name, displayName, hasher.hash(password), role);
        audit.record(user, "USER_CREATED", "user", "USER", String.valueOf(id),
                Map.of("username", name, "role", role));
        return id;
    }

    public void setActive(AuthenticatedUser user, long userId, boolean active) {
        permissions.require(user, PermissionCode.USER_MANAGE);
        requireNotSelf(user, userId, "mengubah status akun sendiri");
        if (!active && isLastActiveOwner(userId)) {
            throw new IllegalArgumentException(
                    "Pengguna owner aktif terakhir tidak dapat dinonaktifkan.");
        }
        users.setActive(userId, active);
        audit.record(user, active ? "USER_ACTIVATED" : "USER_DEACTIVATED", "user",
                "USER", String.valueOf(userId), Map.of("active", active));
    }

    public void changeRole(AuthenticatedUser user, long userId, String roleCode) {
        permissions.require(user, PermissionCode.USER_MANAGE);
        requireNotSelf(user, userId, "mengubah role akun sendiri");
        String role = roleCode == null ? "" : roleCode.trim();
        if (!users.roleExists(role)) {
            throw new IllegalArgumentException("Role tidak ditemukan: " + role);
        }
        Set<String> currentRoles = users.findRolesByUserId(userId);
        if (currentRoles.contains("owner") && !"owner".equals(role)
                && users.countActiveWithRole("owner") <= 1) {
            throw new IllegalArgumentException("Harus tetap ada satu pengguna owner aktif.");
        }
        users.replaceRole(userId, role);
        audit.record(user, "USER_ROLE_CHANGED", "user", "USER", String.valueOf(userId),
                Map.of("role", role));
    }

    public void resetPassword(AuthenticatedUser user, long userId, String newPassword) {
        permissions.require(user, PermissionCode.USER_MANAGE);
        requirePassword(newPassword);
        users.resetPassword(userId, hasher.hash(newPassword));
        audit.record(user, "USER_PASSWORD_RESET", "user", "USER", String.valueOf(userId),
                Map.of("result", "password harus diganti saat login berikutnya"));
    }

    private boolean isLastActiveOwner(long userId) {
        Set<String> roles = users.findRolesByUserId(userId);
        return roles.contains("owner") && users.countActiveWithRole("owner") <= 1;
    }

    private static void requireNotSelf(AuthenticatedUser user, long userId, String action) {
        if (user.user().id() == userId) {
            throw new IllegalArgumentException("Dilarang " + action + ".");
        }
    }

    private static void requirePassword(String password) {
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password minimal 8 karakter.");
        }
    }
}
