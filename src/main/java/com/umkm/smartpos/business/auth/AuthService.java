package com.umkm.smartpos.business.auth;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.data.repository.LoginHistoryRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.User;
import com.umkm.smartpos.util.DateTimeUtil;
import com.umkm.smartpos.util.ValidationUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

/** Logika autentikasi, proteksi brute force, dan password. */
public final class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String GENERIC_FAILURE = "Username atau password salah.";
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCK_MINUTES = 15;

    private final UserRepository userRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final PasswordHasher passwordHasher;
    private final AuditService auditService;
    private final PermissionService permissionService;
    private final Clock clock;

    public AuthService(UserRepository userRepository,
                       LoginHistoryRepository loginHistoryRepository,
                       PasswordHasher passwordHasher,
                       AuditService auditService,
                       PermissionService permissionService,
                       Clock clock) {
        this.userRepository = userRepository;
        this.loginHistoryRepository = loginHistoryRepository;
        this.passwordHasher = passwordHasher;
        this.auditService = auditService;
        this.permissionService = permissionService;
        this.clock = clock;
    }

    public LoginResult login(String rawUsername, CharSequence rawPassword) {
        String username = ValidationUtil.normalizeUsername(rawUsername);
        if (ValidationUtil.isBlank(username) || rawPassword == null || rawPassword.length() == 0) {
            return failure(null, username, "INVALID_INPUT", GENERIC_FAILURE);
        }

        Optional<User> optionalUser = userRepository.findByUsername(username);
        if (optionalUser.isEmpty()) {
            return failure(null, username, "USER_NOT_FOUND", GENERIC_FAILURE);
        }

        User user = optionalUser.get();
        if (!user.active()) {
            return failure(user.id(), username, "INACTIVE", "Akun tidak aktif. Hubungi administrator.");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        if (user.lockedUntil() != null) {
            LocalDateTime lockedUntil = DateTimeUtil.parseIso(user.lockedUntil());
            if (lockedUntil != null && now.isBefore(lockedUntil)) {
                return failure(user.id(), username, "LOCKED",
                        "Akun terkunci sementara. Coba lagi setelah " + DateTimeUtil.display(lockedUntil) + ".");
            }
        }

        if (!passwordHasher.matches(rawPassword, user.passwordHash())) {
            int attempts = user.failedLoginAttempts() + 1;
            boolean lockNow = attempts >= MAX_FAILED_ATTEMPTS;
            String lockedUntil = lockNow
                    ? DateTimeUtil.iso(now.plusMinutes(LOCK_MINUTES))
                    : null;
            userRepository.recordFailedAttempt(user.id(), attempts, lockedUntil);
            String reason = lockNow ? "LOCKED_AFTER_ATTEMPTS" : "BAD_PASSWORD";
            String message = lockNow
                    ? "Terlalu banyak percobaan gagal. Akun dikunci 15 menit."
                    : GENERIC_FAILURE;
            log.warn("Login gagal untuk username={}, attempts={}", username, attempts);
            return failure(user.id(), username, reason, message);
        }

        userRepository.updateAfterLogin(user.id());
        long historyId = loginHistoryRepository.recordAttempt(user.id(), username, true, null);
        AuthenticatedUser authenticated = new AuthenticatedUser(
                userRepository.findById(user.id()).orElse(user),
                userRepository.findRolesByUserId(user.id()),
                userRepository.findPermissionsByUserId(user.id()));
        auditService.record(authenticated, "LOGIN_SUCCESS", "auth",
                Map.of("historyId", historyId, "roles", authenticated.roles()));
        log.info("Login berhasil: username={}, roles={}", username, authenticated.roles());
        return new LoginResult(true, authenticated, historyId, "Berhasil");
    }

    public AuthenticatedUser changePassword(AuthenticatedUser user, CharSequence oldPassword, CharSequence newPassword) {
        if (user == null) {
            throw new IllegalStateException("Tidak ada sesi aktif.");
        }
        if (!passwordHasher.matches(oldPassword, user.user().passwordHash())) {
            throw new IllegalArgumentException("Password lama tidak benar.");
        }
        if (!ValidationUtil.isValidPassword(newPassword == null ? null : newPassword.toString())) {
            throw new IllegalArgumentException("Password baru minimal 8 karakter.");
        }
        if (passwordHasher.matches(newPassword, user.user().passwordHash())) {
            throw new IllegalArgumentException("Password baru tidak boleh sama dengan password lama.");
        }
        String newHash = passwordHasher.hash(newPassword);
        userRepository.updatePassword(user.user().id(), newHash);
        auditService.record(user, "PASSWORD_CHANGED", "auth", Map.of("userId", user.user().id()));
        log.info("Password diperbarui untuk user id={}", user.user().id());
        User refreshed = userRepository.findById(user.user().id()).orElseThrow();
        return new AuthenticatedUser(refreshed, user.roles(), user.permissions());
    }

    public void logout(AuthenticatedUser user, long historyId, String reason) {
        if (historyId > 0) {
            loginHistoryRepository.recordLogout(historyId);
        }
        if (user != null) {
            auditService.record(user, "LOGOUT", "auth", Map.of("reason", reason));
        }
    }

    public boolean hasPermission(AuthenticatedUser user, String code) {
        return permissionService.has(user, code);
    }

    public void requirePermission(AuthenticatedUser user, String code) {
        permissionService.require(user, code);
    }

    private LoginResult failure(Long userId, String username, String reason, String message) {
        loginHistoryRepository.recordAttempt(userId, username, false, reason);
        auditService.recordSystem("LOGIN_FAILED", "auth",
                Map.of("username", username, "reason", reason));
        return new LoginResult(false, null, -1L, message);
    }

    public record LoginResult(boolean success, AuthenticatedUser user, long historyId, String message) {
    }
}
