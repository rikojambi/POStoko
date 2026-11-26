package com.umkm.smartpos.business.admin;

import com.umkm.smartpos.business.audit.AuditService;
import com.umkm.smartpos.business.auth.PermissionService;
import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.repository.BackupRepository;
import com.umkm.smartpos.domain.enums.PermissionCode;
import com.umkm.smartpos.domain.model.AuthenticatedUser;
import com.umkm.smartpos.domain.model.BackupRecord;
import com.umkm.smartpos.util.AppPaths;
import com.umkm.smartpos.util.ChecksumUtil;
import com.umkm.smartpos.util.DateTimeUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Cadangan SQLite nyata dengan checksum, verifikasi integritas, dan pemulihan tertunda. */
public final class BackupService {

    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");

    private final DatabaseManager database;
    private final BackupRepository repository;
    private final PermissionService permissions;
    private final AuditService audit;
    private final long outletId;

    public BackupService(DatabaseManager database, BackupRepository repository,
                         PermissionService permissions, AuditService audit, long outletId) {
        this.database = database;
        this.repository = repository;
        this.permissions = permissions;
        this.audit = audit;
        this.outletId = outletId;
    }

    public BackupRecord create(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.BACKUP_RUN);
        try {
            Path directory = AppPaths.backupDirectory();
            Files.createDirectories(directory);
            Path target = directory.resolve("smartpos-"
                    + LocalDateTime.now().format(FILE_STAMP) + ".db");
            String started = DateTimeUtil.isoNow();
            try (Connection c = database.getConnection(); Statement statement = c.createStatement()) {
                statement.execute("PRAGMA wal_checkpoint(TRUNCATE)");
                statement.execute("VACUUM INTO '" + target.toString().replace("'", "''") + "'");
            }
            String checksum = ChecksumUtil.sha256(target);
            long size = Files.size(target);
            String finished = DateTimeUtil.isoNow();
            long id = repository.record(outletId, "manual", target.toString(), size, checksum,
                    "success", "Cadangan diverifikasi dengan SHA-256", started, finished,
                    user.user().id());
            audit.record(user, "BACKUP_CREATED", "backup", "BACKUP", String.valueOf(id),
                    Map.of("file", target.getFileName().toString(), "size", size));
            return repository.list(1).stream()
                    .filter(record -> record.id() == id)
                    .findFirst()
                    .orElseGet(() -> new BackupRecord(id, "manual", target.toString(), size,
                            checksum, "success", "Cadangan diverifikasi dengan SHA-256",
                            started, finished, user.user().id()));
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("Gagal membuat cadangan database", e);
        }
    }

    public List<BackupRecord> history(AuthenticatedUser user) {
        permissions.require(user, PermissionCode.BACKUP_RUN);
        return repository.list(50);
    }

    public Verification verify(AuthenticatedUser user, String pathText) {
        permissions.require(user, PermissionCode.BACKUP_RUN);
        Path file = Path.of(pathText == null ? "" : pathText.trim()).toAbsolutePath();
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("Berkas cadangan tidak ditemukan.");
        }
        return verify(file, repository.latestChecksum(file.toString()).orElse(null));
    }

    public void stageRestore(AuthenticatedUser user, String pathText) {
        permissions.require(user, PermissionCode.BACKUP_RUN);
        Path file = Path.of(pathText == null ? "" : pathText.trim()).toAbsolutePath();
        Verification verification = verify(file, repository.latestChecksum(file.toString()).orElse(null));
        if (!verification.valid()) {
            throw new IllegalStateException("Cadangan tidak layak dipulihkan: " + verification.message());
        }
        try {
            Path directory = AppPaths.backupDirectory();
            Files.createDirectories(directory);
            Files.copy(file, directory.resolve(PendingRestore.STAGED_FILE),
                    StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(directory.resolve(PendingRestore.CHECKSUM_FILE),
                    verification.checksum());
        } catch (IOException e) {
            throw new IllegalStateException("Gagal menyiapkan pemulihan", e);
        }
        audit.record(user, "RESTORE_STAGED", "backup", "BACKUP", file.getFileName().toString(),
                Map.of("checksum", verification.checksum(), "restartRequired", true));
    }

    public void recordStartupRestore(String message) {
        String now = DateTimeUtil.isoNow();
        repository.recordSystemRestore(outletId, "restore", message, now, now);
        audit.recordSystem("RESTORE_APPLIED", "backup", "BACKUP", "startup",
                Map.of("message", message));
    }

    public List<BackupRecord> startupHistory() {
        return repository.list(50);
    }

    private Verification verify(Path file, String expectedChecksum) {
        try {
            String checksum = ChecksumUtil.sha256(file);
            if (expectedChecksum != null && !expectedChecksum.equalsIgnoreCase(checksum)) {
                return new Verification(false, checksum,
                        "PRAGMA integrity_check belum dijalankan", "Checksum tidak cocok.");
            }
            String url = "jdbc:sqlite:" + file.toString().replace("\\", "/");
            String integrity;
            try (Connection c = DriverManager.getConnection(url);
                 Statement statement = c.createStatement();
                 ResultSet rs = statement.executeQuery("PRAGMA integrity_check")) {
                integrity = rs.next() ? rs.getString(1) : "tidak ada hasil";
            }
            boolean ok = "ok".equalsIgnoreCase(integrity);
            return new Verification(ok, checksum, integrity,
                    ok ? "Cadangan valid dan siap dipulihkan."
                            : "Integritas cadangan rusak: " + integrity);
        } catch (IOException | SQLException e) {
            return new Verification(false, "", "tidak dijalankan",
                    "Gagal memverifikasi cadangan: " + e.getMessage());
        }
    }

    /** Hasil verifikasi cadangan: checksum dan PRAGMA integrity_check SQLite. */
    public record Verification(boolean valid, String checksum, String integrity, String message) {
    }
}
