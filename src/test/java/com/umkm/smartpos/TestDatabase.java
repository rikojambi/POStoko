package com.umkm.smartpos;

import com.umkm.smartpos.data.DatabaseManager;
import com.umkm.smartpos.data.MigrationRunner;

import java.nio.file.Path;

/** Database SQLite sementara untuk pengujian. */
public final class TestDatabase implements AutoCloseable {

    private final DatabaseManager database;

    public TestDatabase(Path tempDir) {
        this.database = new DatabaseManager(tempDir.resolve("smartpos-test.db"));
        new MigrationRunner(database).migrate();
    }

    public DatabaseManager database() {
        return database;
    }

    @Override
    public void close() {
        database.close();
    }
}
