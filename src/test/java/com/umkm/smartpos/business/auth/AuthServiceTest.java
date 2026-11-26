package com.umkm.smartpos.business.auth;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.data.DefaultUserSeeder;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.LoginHistoryRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private UserRepository users;
    private LoginHistoryRepository histories;
    private PasswordHasher hasher;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        users = new UserRepository(test.database());
        histories = new LoginHistoryRepository(test.database());
        hasher = new BCryptPasswordHasher();
        AuditRepository auditRepository = new AuditRepository(test.database());
        AuditService auditService = new AuditService(auditRepository);
        auth = new AuthService(users, histories, hasher, auditService,
                new PermissionService(), Clock.systemDefaultZone());
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void ownerAwalBerhasilLoginDanWajibGantiPassword() {
        new DefaultUserSeeder(users, new AppSettingsRepository(test.database()),
                new AuditRepository(test.database()), hasher).seed();

        AuthService.LoginResult first = auth.login("OWNER", "owner123");
        assertTrue(first.success());
        assertTrue(first.user().user().mustChangePassword());
        assertTrue(first.user().hasPermission(PermissionCode.USER_MANAGE));

        AuthenticatedUser refreshed = auth.changePassword(first.user(), "owner123", "passwordBaru123");
        assertFalse(refreshed.user().mustChangePassword());
        assertTrue(hasher.matches("passwordBaru123", refreshed.user().passwordHash()));

        assertTrue(auth.login("owner", "passwordBaru123").success());
        assertFalse(auth.login("owner", "owner123").success());
    }

    @Test
    void kasirTidakBisaMelihatLabaAtauPengaturan() {
        users.create("kasir1", "Kasir Satu", hasher.hash("kasir123"), "kasir");
        AuthService.LoginResult result = auth.login("kasir1", "kasir123");
        assertTrue(result.success());

        assertTrue(auth.hasPermission(result.user(), PermissionCode.POS_ACCESS));
        assertFalse(auth.hasPermission(result.user(), PermissionCode.REPORT_PROFIT_VIEW));
        assertFalse(auth.hasPermission(result.user(), PermissionCode.SETTINGS_EDIT));
        assertFalse(auth.hasPermission(result.user(), PermissionCode.SALE_DELETE));
        assertThrows(AccessDeniedException.class,
                () -> auth.requirePermission(result.user(), PermissionCode.REPORT_PROFIT_VIEW));
    }

    @Test
    void limaPercobaanSalahMengunciAkun() {
        users.create("manajer1", "Manajer", hasher.hash("manajer123"), "manajer");
        for (int i = 0; i < 5; i++) {
            assertFalse(auth.login("manajer1", "salah").success());
        }
        assertNotNull(users.findByUsername("manajer1").orElseThrow().lockedUntil());

        AuthService.LoginResult locked = auth.login("manajer1", "manajer123");
        assertFalse(locked.success());
        assertTrue(locked.message().contains("terkunci"));
    }

    @Test
    void setiapPercobaanLoginTercatatDiRiwayat() throws SQLException {
        users.create("owner2", "Owner Dua", hasher.hash("owner2123"), "owner");
        auth.login("owner2", "salah");
        auth.login("owner2", "owner2123");

        try (Connection c = test.database().getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT COUNT(*), SUM(CASE WHEN success = 1 THEN 1 ELSE 0 END) FROM login_history")) {
            assertTrue(rs.next());
            assertEquals(2, rs.getInt(1));
            assertEquals(1, rs.getInt(2));
        }
    }
}
