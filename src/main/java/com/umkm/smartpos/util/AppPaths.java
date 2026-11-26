package com.umkm.smartpos.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Menentukan lokasi data aplikasi. Database tidak pernah disimpan di folder instalasi. */
public final class AppPaths {

    private AppPaths() {
    }

    public static Path dataDirectory() {
        String override = System.getProperty("smartpos.data.dir");
        if (override != null && !override.isBlank()) {
            return Paths.get(override).toAbsolutePath().normalize();
        }

        String appData = System.getenv("APPDATA");
        Path base;
        if (appData != null && !appData.isBlank()) {
            base = Paths.get(appData).resolve("UMKM SmartPOS");
        } else {
            base = Paths.get(System.getProperty("user.home")).resolve(".umkm-smartpos");
        }
        return base.toAbsolutePath().normalize();
    }

    public static Path databaseFile() {
        return dataDirectory().resolve("data").resolve("smartpos.db");
    }

    public static Path logDirectory() {
        return dataDirectory().resolve("logs");
    }

    public static Path backupDirectory() {
        return dataDirectory().resolve("backups");
    }

    public static void ensureDirectories() throws IOException {
        Files.createDirectories(dataDirectory());
        Files.createDirectories(databaseFile().getParent());
        Files.createDirectories(logDirectory());
        Files.createDirectories(backupDirectory());
    }
}
