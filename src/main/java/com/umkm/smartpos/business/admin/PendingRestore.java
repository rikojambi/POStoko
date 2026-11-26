package com.umkm.smartpos.business.admin;

import com.umkm.smartpos.util.ChecksumUtil;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Penerapan pemulihan yang ditunda hingga aplikasi dimulai ulang. */
public final class PendingRestore {

    public static final String STAGED_FILE = "pending_restore.db";
    public static final String CHECKSUM_FILE = "pending_restore.sha256";

    private PendingRestore() {
    }

    /**
     * Mengganti database dengan berkas cadangan yang sudah diverifikasi checksum-nya.
     * Dipanggil sebelum DatabaseManager dibuka saat startup.
     */
    public static Optional<String> apply(Path backupDirectory, Path databaseFile) {
        Path staged = backupDirectory.resolve(STAGED_FILE);
        Path marker = backupDirectory.resolve(CHECKSUM_FILE);
        if (!Files.exists(staged)) {
            return Optional.empty();
        }
        try {
            if (!Files.exists(marker)) {
                clear(staged, marker);
                return Optional.of("Pemulihan dibatalkan: berkas checksum tidak ditemukan.");
            }
            String expected = Files.readString(marker).trim();
            String actual = ChecksumUtil.sha256(staged);
            if (expected.isEmpty() || !expected.equalsIgnoreCase(actual)) {
                clear(staged, marker);
                return Optional.of("Pemulihan dibatalkan: checksum cadangan tidak cocok.");
            }
            Path parent = databaseFile.toAbsolutePath().getParent();
            if (parent == null) {
                throw new IOException("Lokasi database tidak valid.");
            }
            Files.createDirectories(parent);
            Path temporary = parent.resolve("smartpos.db.restore-tmp");
            Files.copy(staged, temporary, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(temporary, databaseFile, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException e) {
                Files.move(temporary, databaseFile, StandardCopyOption.REPLACE_EXISTING);
            }
            deleteQuietly(databaseFile.resolveSibling(databaseFile.getFileName() + "-wal"));
            deleteQuietly(databaseFile.resolveSibling(databaseFile.getFileName() + "-shm"));
            clear(staged, marker);
            return Optional.of("Pemulihan database berhasil diterapkan dari cadangan terverifikasi.");
        } catch (IOException e) {
            return Optional.of("Pemulihan gagal diterapkan: " + e.getMessage());
        }
    }

    private static void clear(Path staged, Path marker) throws IOException {
        Files.deleteIfExists(staged);
        Files.deleteIfExists(marker);
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Berkas journal yang tidak bisa dihapus akan ditangani SQLite saat dibuka.
        }
    }
}
