package com.umkm.smartpos.data;

import com.umkm.smartpos.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseMigrationTest {

    @TempDir
    Path tempDir;

    @Test
    void migrationMembuatTabelDanDataReferensi() throws Exception {
        try (TestDatabase test = new TestDatabase(tempDir)) {
            try (Connection c = test.database().getConnection()) {
                assertEquals(2L, count(c, "schema_migrations"));
                assertEquals(5L, count(c, "roles"));
                assertEquals(35L, count(c, "permissions"));
                assertEquals(1L, count(c, "outlets"));
                assertEquals("light", value(c, "SELECT value FROM app_settings WHERE \"key\" = 'theme'"));

                assertTrue(tableExists(c, "sales"));
                assertTrue(tableExists(c, "stock_movements"));
                assertTrue(tableExists(c, "cash_sessions"));
                assertTrue(tableExists(c, "audit_logs"));
            }
        }
    }

    @Test
    void migrationDiUlangTidakMenduplikasiData() throws Exception {
        try (TestDatabase test = new TestDatabase(tempDir)) {
            new MigrationRunner(test.database()).migrate();
            try (Connection c = test.database().getConnection()) {
                assertEquals(2L, count(c, "schema_migrations"));
                assertEquals(5L, count(c, "roles"));
            }
        }
    }

    @Test
    void foreignKeyAktifPadaKoneksi() throws Exception {
        try (TestDatabase test = new TestDatabase(tempDir);
             Connection c = test.database().getConnection();
             Statement statement = c.createStatement();
             ResultSet rs = statement.executeQuery("PRAGMA foreign_keys")) {
            assertTrue(rs.next());
            assertEquals(1, rs.getInt(1));
        }
    }

    private long count(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private String value(Connection c, String sql) throws SQLException {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getString(1);
        }
    }

    private boolean tableExists(Connection c, String table) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT 1 FROM sqlite_master WHERE type='table' AND name='" + table + "'")) {
            return rs.next();
        }
    }
}
