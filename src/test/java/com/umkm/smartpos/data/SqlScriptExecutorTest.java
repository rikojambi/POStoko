package com.umkm.smartpos.data;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlScriptExecutorTest {

    @Test
    void memisahkanPernyataanDanMengabaikanKomentar() {
        String script = """
                -- komentar satu baris; bukan statement
                CREATE TABLE a(id INTEGER); /* komentar; blok */
                INSERT INTO a VALUES(1);
                INSERT INTO a VALUES(2); -- trailing
                """;
        List<String> statements = SqlScriptExecutor.splitStatements(script);
        assertEquals(3, statements.size());
        assertTrue(statements.get(0).startsWith("CREATE TABLE a"));
        assertTrue(statements.get(1).contains("VALUES(1)"));
        assertTrue(statements.get(2).contains("VALUES(2)"));
    }

    @Test
    void titikKomaDiDalamStringTidakMemotongStatement() {
        String script = "INSERT INTO t(nama) VALUES('A;B'); INSERT INTO t(nama) VALUES('C');";
        List<String> statements = SqlScriptExecutor.splitStatements(script);
        assertEquals(2, statements.size());
        assertTrue(statements.get(0).contains("'A;B'"));
    }
}
