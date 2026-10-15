package vn.edu.iuh.musicstore.ai;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

final class VectorContent {
    static String id(String id) {
        return UUID.nameUUIDFromBytes(("musicstore:product:" + id).getBytes(StandardCharsets.UTF_8)).toString();
    }

    static String hash(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String base(Map<String, Object> row) {
        String[] keys = {
            "name", "category", "brand", "description", "material", "skill_level", "origin", "instrument_type",
                "input_ports", "output_ports", "string_spec", "mic_type", "phantom_power"
        };
        String[] labels = {
            "Nhạc cụ", "Danh mục", "Thương hiệu", "Mô tả", "Chất liệu", "Trình độ", "Nguồn gốc", "Dòng nhạc cụ",
                "Cổng vào", "Cổng ra", "Loại dây", "Loại micro", "Phantom 48V"
        };
        StringJoiner out = new StringJoiner("; ");
        for (int i = 0; i < keys.length; i++)
            out.add(labels[i] + ": " + Objects.toString(row.get(keys[i]), ""));
        String editorial = Objects.toString(row.get("search_text"), "");
        if (!editorial.isBlank())
            out.add("Nội dung tư vấn: " + editorial);
        return out.toString();
    }
}
