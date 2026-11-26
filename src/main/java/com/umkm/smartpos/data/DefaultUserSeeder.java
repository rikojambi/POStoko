package com.umkm.smartpos.data;

import com.umkm.smartpos.business.auth.PasswordHasher;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;

/** Membuat akun owner pertama kali. Password hash tidak pernah ditulis di SQL migration. */
public final class DefaultUserSeeder {

    private static final Logger log = LoggerFactory.getLogger(DefaultUserSeeder.class);
    private static final String DEFAULT_PASSWORD = "owner123";

    private final UserRepository userRepository;
    private final AppSettingsRepository settingsRepository;
    private final AuditRepository auditRepository;
    private final PasswordHasher passwordHasher;

    public DefaultUserSeeder(UserRepository userRepository,
                             AppSettingsRepository settingsRepository,
                             AuditRepository auditRepository,
                             PasswordHasher passwordHasher) {
        this.userRepository = userRepository;
        this.settingsRepository = settingsRepository;
        this.auditRepository = auditRepository;
        this.passwordHasher = passwordHasher;
    }

    public void seed() {
        if (userRepository.existsAnyUser()) {
            return;
        }
        String username = settingsRepository.get("initial_username", "owner");
        String rawPassword = System.getenv().getOrDefault("SMARTPOS_INITIAL_PASSWORD", DEFAULT_PASSWORD);
        String fullName = settingsRepository.get("store_name", "UMKM SmartPOS") + " - Owner";
        String hash = passwordHasher.hash(rawPassword);
        long id = userRepository.create(username, fullName, hash, "owner");
        auditRepository.record(id, username, "INITIAL_USER_CREATED", "auth", "USER",
                String.valueOf(id), Map.of("mustChangePassword", true));
        log.warn("Akun owner awal dibuat: {}. Password harus diganti saat login pertama.", username);
    }
}
