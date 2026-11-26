package com.umkm.smartpos.business.admin;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.AccessDeniedException;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuditLogRow;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.User;
import com.umkm.smartpos.util.DateTimeUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian pencarian audit log dengan filter nyata dan pembatasan permission. */
class AdminAuditServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private AuditRepository auditRepository;
    private AdminAuditService service;
    private AuthenticatedUser owner;
    private AuthenticatedUser kasir;
    private String yesterday;
    private String today;

    @BeforeEach
    void setUp() {
        test = new TestDatabase(tempDir);
        UserRepository users = new UserRepository(test.database());
        BCryptPasswordHasher hasher = new BCryptPasswordHasher();
        long ownerId = users.create("owner", "Owner", hasher.hash("owner123"), "owner");
        long kasirId = users.create("kasir", "Kasir", hasher.hash("kasir123"), "kasir");
        User ownerRow = users.findById(ownerId).orElseThrow();
        User kasirRow = users.findById(kasirId).orElseThrow();
        owner = new AuthenticatedUser(ownerRow, Set.of("owner"), Set.of(PermissionCode.AUDIT_VIEW));
        kasir = new AuthenticatedUser(kasirRow, Set.of("kasir"), Set.of());

        auditRepository = new AuditRepository(test.database());
        service = new AdminAuditService(auditRepository, new PermissionService());
        AuditService audit = new AuditService(auditRepository);
        audit.record(owner, "SETTINGS_UPDATED", "settings", "SETTINGS", "1", Map.of("keys", "tax_rate"));
        audit.record(owner, "USER_CREATED", "admin", "USER", "2", Map.of("username", "kasir2"));
        audit.recordSystem("RESTORE_APPLIED", "backup", Map.of("message", "restored"));

        yesterday = LocalDate.now().minusDays(1).format(DateTimeUtil.DISPLAY_DATE);
        today = LocalDate.now().format(DateTimeUtil.DISPLAY_DATE);
        setTime("SETTINGS_UPDATED", LocalDate.now().minusDays(1).atTime(9, 30));
        setTime("USER_CREATED", LocalDate.now().atTime(11, 15));
        setTime("RESTORE_APPLIED", LocalDate.now().atTime(12, 0));
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
    }

    @Test
    void pencarianMengembalikanAuditDariDatabase() {
        List<AuditLogRow> rows = service.search(owner, "", "", "", "", 50);
        assertTrue(rows.size() >= 3);
        assertTrue(rows.stream().anyMatch(row -> "SETTINGS_UPDATED".equals(row.action())
                && row.details().contains("tax_rate")));
        assertTrue(rows.stream().anyMatch(row -> "RESTORE_APPLIED".equals(row.action())
                && "sistem".equals(row.username())));
    }

    @Test
    void filterRentangPenggunaDanAksiBekerja() {
        assertTrue(service.search(owner, yesterday, yesterday, "", "", 50).stream()
                .allMatch(row -> "SETTINGS_UPDATED".equals(row.action())));
        assertTrue(service.search(owner, yesterday, today, "owner", "USER", 50).stream()
                .allMatch(row -> "owner".equals(row.username()) && row.action().contains("USER")));
        assertEquals(1, service.search(owner, "", "", "", "RESTORE_APPLIED", 50).size());
    }

    @Test
    void tanggalSalahDanAksesTanpaPermissionDitolak() {
        assertThrows(IllegalArgumentException.class,
                () -> service.search(owner, "hari ini", today, "", "", 50));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(owner, "32/01/2026", today, "", "", 50));
        assertThrows(IllegalArgumentException.class,
                () -> service.search(owner, today, yesterday, "", "", 50));
        assertThrows(AccessDeniedException.class,
                () -> service.search(kasir, "", "", "", "", 50));
    }

    private void setTime(String action, java.time.LocalDateTime time) {
        try (Connection c = test.database().getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE audit_logs SET created_at = ? WHERE action = ?")) {
            ps.setString(1, DateTimeUtil.iso(time));
            ps.setString(2, action);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal mengatur waktu audit uji", e);
        }
    }
}
