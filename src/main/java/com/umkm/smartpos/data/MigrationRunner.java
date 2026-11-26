package com.umkm.smartpos.data;

import com.umkm.smartpos.util.DateTimeUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/** Menjalankan migration SQL versi-by-versi dan mencatatnya di schema_migrations. */
public final class MigrationRunner {

    private static final Logger log = LoggerFactory.getLogger(MigrationRunner.class);
    private static final String MIGRATION_DIR = "db/migrations";

    private final DatabaseManager database;

    public MigrationRunner(DatabaseManager database) {
        this.database = database;
    }

    public int migrate() {
        try (Connection connection = database.getConnection()) {
            ensureMigrationTable(connection);
            List<String> scripts = findScripts();
            int applied = 0;

            for (String resource : scripts) {
                String fileName = resource.substring(resource.lastIndexOf('/') + 1);
                String version = fileName.split("__", 2)[0];
                if (isApplied(connection, version)) {
                    log.debug("Migration {} sudah diterapkan, dilewati", version);
                    continue;
                }

                String sql = readResource(resource);
                connection.setAutoCommit(false);
                try {
                    SqlScriptExecutor.execute(connection, sql);
                    try (PreparedStatement insert = connection.prepareStatement(
                            "INSERT INTO schema_migrations(version, description, script_length, applied_at) VALUES (?, ?, ?, ?)")) {
                        insert.setString(1, version);
                        insert.setString(2, fileName);
                        insert.setInt(3, sql.length());
                        insert.setString(4, DateTimeUtil.isoNow());
                        insert.executeUpdate();
                    }
                    connection.commit();
                    applied++;
                    log.info("Migration {} berhasil diterapkan", version);
                } catch (Exception e) {
                    connection.rollback();
                    throw new IllegalStateException("Gagal menerapkan migration " + version, e);
                } finally {
                    connection.setAutoCommit(true);
                }
            }
            return applied;
        } catch (Exception e) {
            throw new IllegalStateException("Gagal menjalankan migration database", e);
        }
    }

    private void ensureMigrationTable(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        version TEXT PRIMARY KEY,
                        description TEXT NOT NULL,
                        script_length INTEGER NOT NULL,
                        applied_at TEXT NOT NULL
                    )
                    """);
        }
    }

    private boolean isApplied(Connection connection, String version) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM schema_migrations WHERE version = ?")) {
            ps.setString(1, version);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private String readResource(String resource) throws IOException {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        try (InputStream in = loader.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Resource migration tidak ditemukan: " + resource);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private List<String> findScripts() throws Exception {
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        URL dirUrl = loader.getResource(MIGRATION_DIR);
        if (dirUrl == null) {
            throw new IOException("Direktori migration tidak ditemukan: " + MIGRATION_DIR);
        }

        List<String> result = new ArrayList<>();
        if ("file".equalsIgnoreCase(dirUrl.getProtocol())) {
            Path dir = Paths.get(dirUrl.toURI());
            try (var stream = Files.list(dir)) {
                stream.filter(p -> p.getFileName().toString().endsWith(".sql"))
                        .map(p -> MIGRATION_DIR + "/" + p.getFileName())
                        .forEach(result::add);
            }
        } else if ("jar".equalsIgnoreCase(dirUrl.getProtocol())) {
            JarURLConnection connection = (JarURLConnection) dirUrl.openConnection();
            try (JarFile jar = connection.getJarFile()) {
                jar.stream()
                        .map(JarEntry::getName)
                        .filter(name -> name.startsWith(MIGRATION_DIR + "/") && name.endsWith(".sql"))
                        .forEach(result::add);
            }
        } else {
            throw new IOException("Protokol resource migration tidak didukung: " + dirUrl.getProtocol());
        }

        result.sort(Comparator.naturalOrder());
        if (result.isEmpty()) {
            throw new IOException("Tidak ada file migration di " + MIGRATION_DIR);
        }
        return result;
    }
}
