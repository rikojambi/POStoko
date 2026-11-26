package com.umkm.smartpos.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PdfUtilTest {

    @TempDir
    Path tempDir;

    @Test
    void menulisPdfStrukYangValid() throws IOException {
        Path target = tempDir.resolve("struk.pdf");
        PdfUtil.writeReceipt(target, List.of("TOKO UJI", "INV/20261126/0001", "TOTAL Rp 50.000"), 80);

        byte[] bytes = Files.readAllBytes(target);
        String content = new String(bytes, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertTrue(content.startsWith("%PDF-1.4"));
        assertTrue(content.contains("/Type /Catalog"));
        assertTrue(content.contains("/BaseFont /Courier"));
        assertTrue(content.contains("INV/20261126/0001"));
        assertTrue(content.trim().endsWith("%%EOF"));
        assertTrue(content.contains("startxref"));
    }
}
