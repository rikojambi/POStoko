package com.umkm.smartpos.business.admin;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.AccessDeniedException;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.User;
import com.umkm.smartpos.domain.model.UserRow;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian manajemen pengguna, role, dan pengamanan akun owner terakhir. */
class UserManagementServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private UserRepository users;
    private PasswordHasher hasher;
    private AuditRepository auditRepository;
    private UserManagementService service;
    private AuthenticatedUser admin;
    private AuthenticatedUser adminActor;
    private long adminId;
    private long ownerId;
    private long kasirId;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        users = new UserRepository(test.database());
        hasher = new BCryptPasswordHasher();
        adminId = users.create("admin", "Administrator", hasher.hash("admin123"), "administrator");
        ownerId = users.create("owner", "Owner", hasher.hash("owner123"), "owner");
        kasirId = users.create("kasir", "Kasir", hasher.hash("kasir123"), "kasir");
        admin = loggedIn(adminId, "administrator");
        adminActor = loggedIn(adminId, "administrator");
        auditRepository = new AuditRepository(test.database());
        service = new UserManagementService(users, hasher, new PermissionService(),
                new AuditService(auditRepository));
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void buatPenggunaMenyimpanHashPasswordRoleDanAudit() {
        long id = service.create(admin, "kasir2", "Kasir Dua", "kasir123", "kasir");

        UserRow row = users.listAll().stream()
                .filter(value -> value.id() == id)
                .findFirst()
                .orElseThrow();
        assertTrue(row.active());
        assertTrue(row.mustChangePassword());
        assertTrue(row.roles().contains("kasir"));
        assertTrue(hasher.matches("kasir123", users.findById(id).orElseThrow().passwordHash()));
        var auditRow = auditRepository.search("", "", "", "USER_CREATED", 10).get(0);
        assertEquals("admin", auditRow.username());
        assertTrue(auditRow.details().contains("kasir2"));
    }

    @Test
    void validasiDataPenggunaMenolakInputBuruk() {
        assertThrows(IllegalArgumentException.class,
                () -> service.create(admin, "ab", "Nama", "password123", "kasir"));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(admin, "kasir", "Kasir Satu", "password123", "kasir"));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(admin, "kasir3", "Kasir Tiga", "password123", "role_tidak_ada"));
        assertThrows(IllegalArgumentException.class,
                () -> service.create(admin, "kasir4", "Kasir Empat", "pendek", "kasir"));
        assertThrows(IllegalArgumentException.class,
                () -> service.resetPassword(admin, kasirId, "pendek"));
    }

    @Test
    void statusRoleDanPasswordDapatDiubahSesuaiPermission() {
        service.setActive(admin, kasirId, false);
        assertFalse(users.findById(kasirId).orElseThrow().active());
        service.setActive(admin, kasirId, true);
        assertTrue(users.findById(kasirId).orElseThrow().active());

        service.changeRole(admin, kasirId, "manajer");
        assertTrue(users.findRolesByUserId(kasirId).contains("manajer"));

        service.resetPassword(admin, kasirId, "passwordBaru123");
        assertTrue(hasher.matches("passwordBaru123", users.findById(kasirId).orElseThrow().passwordHash()));
        assertTrue(users.findById(kasirId).orElseThrow().mustChangePassword());

        var actions = auditRepository.search("", "", "", "", 50).stream()
                .map(row -> row.action())
                .toList();
        assertTrue(actions.contains("USER_ACTIVATED"));
        assertTrue(actions.contains("USER_DEACTIVATED"));
        assertTrue(actions.contains("USER_ROLE_CHANGED"));
        assertTrue(actions.contains("USER_PASSWORD_RESET"));
    }

    @Test
    void akunSendiriDanOwnerAktifTerakhirDilindungi() {
        assertThrows(IllegalArgumentException.class, () -> service.setActive(admin, adminId, false));
        assertThrows(IllegalArgumentException.class, () -> service.changeRole(admin, adminId, "kasir"));

        assertThrows(IllegalArgumentException.class, () -> service.setActive(adminActor, ownerId, false));
        assertThrows(IllegalArgumentException.class, () -> service.changeRole(adminActor, ownerId, "kasir"));
        assertTrue(users.findById(ownerId).orElseThrow().active());
        assertTrue(users.findRolesByUserId(ownerId).contains("owner"));
    }

    @Test
    void penggunaTanpaPermissionUserManageDitolak() {
        AuthenticatedUser kasir = loggedIn(kasirId, "kasir", Set.of());
        assertThrows(AccessDeniedException.class, () -> service.list(kasir));
        assertThrows(AccessDeniedException.class, () -> service.roles(kasir));
        assertThrows(AccessDeniedException.class,
                () -> service.create(kasir, "kasir5", "Kasir Lima", "password123", "kasir"));
        assertThrows(AccessDeniedException.class, () -> service.setActive(kasir, kasirId, false));
        assertThrows(AccessDeniedException.class, () -> service.changeRole(kasir, kasirId, "manajer"));
        assertThrows(AccessDeniedException.class,
                () -> service.resetPassword(kasir, kasirId, "password123"));
    }

    private AuthenticatedUser loggedIn(long id, String role) {
        return loggedIn(id, role, Set.of(PermissionCode.USER_MANAGE));
    }

    private AuthenticatedUser loggedIn(long id, String role, Set<String> permissions) {
        User user = users.findById(id).orElseThrow();
        return new AuthenticatedUser(user, Set.of(role), permissions);
    }
}
