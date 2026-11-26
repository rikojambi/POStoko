package com.umkm.smartpos.business.admin;

import com.umkm.smartpos.TestDatabase;
import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.AccessDeniedException;
import com.umkm.smartpos.business.auth.BCryptPasswordHasher;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.repository.AppSettingsRepository;
import com.umkm.smartpos.data.repository.AuditRepository;
import com.umkm.smartpos.data.repository.BackupRepository;
import com.umkm.smartpos.data.repository.UserRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.BackupRecord;
import com.umkm.smartpos.domain.model.User;
import com.umkm.smartpos.util.AppPaths;
import com.umkm.smartpos.util.ChecksumUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pengujian backup SHA-256, deteksi perubahan, dan pemulihan tertunda dengan SQLite nyata. */
class BackupServiceTest {

    @TempDir
    Path tempDir;

    private TestDatabase test;
    private BackupService service;
    private AuditRepository auditRepository;
    private AppSettingsRepository settings;
    private AuthenticatedUser owner;
    private AuthenticatedUser kasir;

    @BeforeEach
    void setUp() {
        System.setProperty("smartpos.data.dir", tempDir.resolve("appdata").toString());
        test = new TestDatabase(tempDir);
        UserRepository users = new UserRepository(test.database());
        BCryptPasswordHasher hasher = new BCryptPasswordHasher();
        long ownerId = users.create("owner", "Owner", hasher.hash("owner123"), "owner");
        long kasirId = users.create("kasir", "Kasir", hasher.hash("kasir123"), "kasir");
        User ownerRow = users.findById(ownerId).orElseThrow();
        User kasirRow = users.findById(kasirId).orElseThrow();
        owner = new AuthenticatedUser(ownerRow, Set.of("owner"), Set.of(PermissionCode.BACKUP_RUN));
        kasir = new AuthenticatedUser(kasirRow, Set.of("kasir"), Set.of());

        auditRepository = new AuditRepository(test.database());
        settings = new AppSettingsRepository(test.database());
        service = new BackupService(test.database(), new BackupRepository(test.database()),
                new PermissionService(), new AuditService(auditRepository), 1L);
    }

    @AfterEach
    void tearDown() {
        if (test != null) {
            test.close();
        }
        System.clearProperty("smartpos.data.dir");
    }

    @Test
    void cadanganDibuatDiverifikasiDanDicatat() throws Exception {
        BackupRecord record = service.create(owner);
        Path file = Path.of(record.path());

        assertTrue(Files.isRegularFile(file));
        assertTrue(record.size() > 0);
        assertEquals(64, record.checksum().length());
        assertEquals(record.checksum(), ChecksumUtil.sha256(file));
        assertEquals("success", record.status());
        assertTrue(service.history(owner).stream().anyMatch(value -> value.id() == record.id()));

        BackupService.Verification verification = service.verify(owner, record.path());
        assertTrue(verification.valid());
        assertEquals("ok", verification.integrity());
        assertEquals(1, auditRepository.search("", "", "", "BACKUP_CREATED", 10).size());
    }

    @Test
    void perubahanSatuByteCadanganTerdeteksi() throws Exception {
        BackupRecord record = service.create(owner);
        Files.writeString(Path.of(record.path()), "RUSAK", StandardOpenOption.APPEND);

        BackupService.Verification verification = service.verify(owner, record.path());
        assertFalse(verification.valid());
        assertTrue(verification.message().contains("Checksum"));
    }

    @Test
    void pemulihanTertundaMenggantiDatabaseDariCadanganTerverifikasi() throws Exception {
        BackupRecord record = service.create(owner);
        settings.set("restore_marker", "ada");

        service.stageRestore(owner, record.path());
        Path backupDirectory = AppPaths.backupDirectory();
        assertTrue(Files.exists(backupDirectory.resolve(PendingRestore.STAGED_FILE)));
        assertTrue(Files.exists(backupDirectory.resolve(PendingRestore.CHECKSUM_FILE)));
        assertEquals(1, auditRepository.search("", "", "", "RESTORE_STAGED", 10).size());

        Path target = tempDir.resolve("restore-target.db");
        Files.writeString(target, "database lama");
        Optional<String> message = PendingRestore.apply(backupDirectory, target);

        assertTrue(message.isPresent());
        assertTrue(message.get().contains("berhasil"));
        assertFalse(Files.exists(backupDirectory.resolve(PendingRestore.STAGED_FILE)));
        assertFalse(Files.exists(backupDirectory.resolve(PendingRestore.CHECKSUM_FILE)));
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + target.toString().replace("\\", "/"));
             Statement statement = c.createStatement();
             ResultSet rs = statement.executeQuery(
                     "SELECT value FROM app_settings WHERE \"key\" = 'restore_marker'")) {
            assertFalse(rs.next(), "cadangan dibuat sebelum marker, sehingga marker tidak boleh muncul");
        }
    }

    @Test
    void checksumCadanganTidakCocokMembatalkanPemulihan() throws Exception {
        BackupRecord record = service.create(owner);
        service.stageRestore(owner, record.path());
        Path backupDirectory = AppPaths.backupDirectory();
        Files.writeString(backupDirectory.resolve(PendingRestore.STAGED_FILE),
                "RUSAK", StandardOpenOption.APPEND);

        Path target = tempDir.resolve("restore-target.db");
        Files.writeString(target, "database lama");
        Optional<String> message = PendingRestore.apply(backupDirectory, target);

        assertTrue(message.isPresent());
        assertTrue(message.get().contains("checksum"));
        assertEquals("database lama", Files.readString(target));
        assertFalse(Files.exists(backupDirectory.resolve(PendingRestore.STAGED_FILE)));
        assertFalse(Files.exists(backupDirectory.resolve(PendingRestore.CHECKSUM_FILE)));
    }

    @Test
    void tanpaCadanganTertundaTidakAdaYangDiterapkan() throws Exception {
        Path target = tempDir.resolve("restore-target.db");
        Files.writeString(target, "database lama");
        assertTrue(PendingRestore.apply(AppPaths.backupDirectory(), target).isEmpty());
        assertEquals("database lama", Files.readString(target));
    }

    @Test
    void operasiCadanganMenolakPenggunaTanpaPermission() {
        assertThrows(AccessDeniedException.class, () -> service.create(kasir));
        assertThrows(AccessDeniedException.class, () -> service.history(kasir));
        assertThrows(AccessDeniedException.class, () -> service.verify(kasir, "apa.db"));
        assertThrows(AccessDeniedException.class, () -> service.stageRestore(kasir, "apa.db"));
    }
}
