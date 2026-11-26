package com.umkm.smartpos.data;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Pengelola koneksi SQLite berbasis HikariCP. */
public final class DatabaseManager implements AutoCloseable {

    private final Path databasePath;
    private final HikariDataSource dataSource;

    public DatabaseManager(Path databasePath) {
        this.databasePath = databasePath.toAbsolutePath().normalize();
        Path parent = this.databasePath.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (Exception e) {
                throw new IllegalStateException("Gagal membuat direktori database: " + parent, e);
            }
        }

        HikariConfig config = new HikariConfig();
        config.setPoolName("SmartPosPool");
        config.setDataSourceClassName("org.sqlite.SQLiteDataSource");
        config.addDataSourceProperty("url", "jdbc:sqlite:" + this.databasePath);
        config.addDataSourceProperty("busyTimeout", "5000");
        config.setConnectionInitSql("PRAGMA foreign_keys = ON");
        config.setMaximumPoolSize(4);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10_000);
        config.setIdleTimeout(60_000);
        config.setMaxLifetime(1_800_000);
        config.setLeakDetectionThreshold(15_000);

        this.dataSource = new HikariDataSource(config);
        enableWriteAheadLog();
    }

    private void enableWriteAheadLog() {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA synchronous=NORMAL");
        } catch (SQLException e) {
            throw new IllegalStateException("Gagal menginisialisasi SQLite WAL", e);
        }
    }

    public Connection getConnection() throws SQLException {
        return dataSource.getConnection();
    }

    public Path databasePath() {
        return databasePath;
    }

    public boolean isClosed() {
        return dataSource.isClosed();
    }

    @Override
    public void close() {
        if (!dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
