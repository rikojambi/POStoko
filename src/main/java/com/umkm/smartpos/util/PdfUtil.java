package com.umkm.smartpos.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Penulis PDF sederhana untuk struk tanpa dependensi printer eksternal. */
public final class PdfUtil {

    private PdfUtil() {
    }

    public static void writeReceipt(Path target, List<String> lines, int paperSize) throws IOException {
        float width = paperSize == 58 ? 165f : paperSize == 80 ? 227f : 595f;
        float height = paperSize >= 210 ? 842f : 842f;
        float fontSize = paperSize == 58 ? 7f : paperSize == 80 ? 7.5f : 10f;
        float margin = paperSize >= 210 ? 48f : 12f;
        int linesPerPage = paperSize >= 210 ? 58 : 68;

        List<List<String>> pages = new ArrayList<>();
        for (int start = 0; start < lines.size(); start += linesPerPage) {
            pages.add(new ArrayList<>(lines.subList(start, Math.min(start + linesPerPage, lines.size()))));
        }
        if (pages.isEmpty()) {
            pages.add(List.of(""));
        }

        int pageCount = pages.size();
        int firstPageObject = 4;
        int firstContentObject = firstPageObject + pageCount;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Map<Integer, Integer> offsets = new LinkedHashMap<>();

        append(out, "%PDF-1.4\n");
        writeObject(out, offsets, 1, "<< /Type /Catalog /Pages 2 0 R >>");

        StringBuilder kids = new StringBuilder("[");
        for (int i = 0; i < pageCount; i++) {
            if (i > 0) {
                kids.append(' ');
            }
            kids.append(firstPageObject + i).append(" 0 R");
        }
        kids.append(']');
        writeObject(out, offsets, 2, "<< /Type /Pages /Kids " + kids + " /Count " + pageCount + " >>");
        writeObject(out, offsets, 3,
                "<< /Type /Font /Subtype /Type1 /BaseFont /Courier /Encoding /WinAnsiEncoding >>");

        for (int i = 0; i < pageCount; i++) {
            int pageObject = firstPageObject + i;
            int contentObject = firstContentObject + i;
            String dictionary = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 "
                    + width + " " + height + "] /Resources << /Font << /F1 3 0 R >> >>"
                    + " /Contents " + contentObject + " 0 R >>";
            writeObject(out, offsets, pageObject, dictionary);

            StringBuilder content = new StringBuilder("BT\n/F1 ")
                    .append(fontSize).append(" Tf\n")
                    .append(fontSize + 3).append(" TL\n")
                    .append(margin).append(' ').append(height - margin).append(" Td\n");
            for (String line : pages.get(i)) {
                content.append('(').append(escape(line)).append(") Tj\nT*\n");
            }
            content.append("ET\n");
            byte[] bytes = content.toString().getBytes(StandardCharsets.ISO_8859_1);
            writeObject(out, offsets, contentObject, "<< /Length " + bytes.length + " >>\nstream\n"
                    + new String(bytes, StandardCharsets.ISO_8859_1) + "endstream");
        }

        int xrefOffset = out.size();
        int size = firstContentObject + pageCount;
        append(out, "xref\n0 " + size + "\n");
        append(out, "0000000000 65535 f \n");
        for (int object = 1; object < size; object++) {
            append(out, String.format("%010d 00000 n %n", offsets.getOrDefault(object, 0)));
        }
        append(out, "trailer\n<< /Size " + size + " /Root 1 0 R >>\nstartxref\n"
                + xrefOffset + "\n%%EOF\n");
        Files.write(target, out.toByteArray());
    }

    private static void writeObject(ByteArrayOutputStream out, Map<Integer, Integer> offsets,
                                    int number, String body) throws IOException {
        offsets.put(number, out.size());
        append(out, number + " 0 obj\n" + body + "\nendobj\n");
    }

    private static void append(ByteArrayOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.ISO_8859_1);
        out.write(bytes);
    }

    private static String escape(String text) {
        StringBuilder result = new StringBuilder();
        for (char value : text.toCharArray()) {
            char safe = value < 32 || value > 126 ? '?' : value;
            if (safe == '\\' || safe == '(' || safe == ')') {
                result.append('\\');
            }
            result.append(safe);
        }
        return result.toString();
    }
}
