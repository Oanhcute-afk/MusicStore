package vn.edu.iuh.musicstore.controller;

import org.springframework.http.*;
import java.util.Base64;
import java.util.Map;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** A JSON transport avoids attachment interception by external download managers. */
final class PdfDownloadResponse {
    private PdfDownloadResponse() {}

    static void validate(byte[] bytes) throws IOException {
        if (bytes == null || bytes.length < 12 || !new String(bytes, 0, 5, StandardCharsets.US_ASCII).equals("%PDF-"))
            throw new IOException("Dữ liệu PDF không hợp lệ");
        int start = Math.max(0, bytes.length - 1024);
        if (!new String(bytes, start, bytes.length - start, StandardCharsets.US_ASCII).stripTrailing().endsWith("%%EOF"))
            throw new IOException("Dữ liệu PDF chưa hoàn chỉnh");
    }

    static ResponseEntity<byte[]> binary(byte[] bytes, String name) throws IOException {
        validate(bytes);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .contentType(MediaType.APPLICATION_PDF).contentLength(bytes.length)
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + name).body(bytes);
    }

    static ResponseEntity<Map<String, Object>> json(byte[] bytes, String name) throws IOException {
        validate(bytes);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("filename", name, "size", bytes.length, "base64", Base64.getEncoder().encodeToString(bytes)));
    }
}
