package vn.edu.iuh.musicstore.service;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;

@Service
public class CatalogQuality {
    private final JdbcTemplate db;
    private final ObjectMapper mapper;
    public CatalogQuality(JdbcTemplate db, ObjectMapper mapper) {
        this.db = db;
        this.mapper = mapper;
    }

    private boolean exists(String sql, long id) {
        return db.queryForObject(sql, Integer.class, id) > 0;
    }

    private boolean text(Object o) {
        return o != null && !o.toString().isBlank();
    }

    private boolean media(Object o) {
        if (!text(o))
            return false;
        String s = o.toString().toLowerCase(Locale.ROOT);
        return !s.contains("placehold") && !s.contains("placeholder") && !s.endsWith(".svg");
    }

    private boolean filled(JsonNode n) {
        if (n == null || n.isNull())
            return false;
        if (n.isArray()) {
            if (n.isEmpty())
                return false;
            for (var x : n)
                if (!filled(x))
                    return false;
            return true;
        }
        return n.isTextual() && !n.asText().isBlank();
    }

    public Map<String, Object> check(long id) {
        var rows = db.queryForList("SELECT p.*,c.is_active AS category_active,b.is_active AS brand_active FROM products p JOIN categories c ON c.id=p.category_id LEFT JOIN brands b ON b.id=p.brand_id WHERE p.id=?",
            id);
        if (rows.isEmpty())
            throw ErrorUtil.notFound("Không tìm thấy sản phẩm");
        var p = rows.get(0);
        var editorial = db.queryForList("SELECT content_json FROM product_editorials WHERE product_id=?", String.class,
            id);
        JsonNode e = null;
        try {
            if (!editorial.isEmpty())
                e = mapper.readTree(editorial.get(0));
        } catch (Exception ignored) {}
        final JsonNode content = e;
        boolean details = content != null && List.of("intro", "quick", "highlights", "audience", "experience",
            "explain", "pros", "cons", "extras").stream().allMatch(k -> filled(content.get(k)));
        boolean faq = e != null && filled(e.get("faq"));
        var checks = new ArrayList<Map<String, Object>>();
        add(checks, "general", "Thông tin chung", text(p.get("name")) && text(p.get("sku_code")) && text(p.get("description"))
            && text(p.get("instrument_type")) && text(p.get("slug")) && truth(p.get("category_active")) && (p.get("brand_id") == null
            || truth(p.get("brand_active"))), true);
        add(checks, "variants", "Giá và biến thể", exists("SELECT COUNT(*) FROM product_variants WHERE product_id=? AND is_active=1 AND price>=0",
            id), true);
        add(checks, "images", "Hình ảnh", media(p.get("main_image_url")) || db.queryForList("SELECT image_url FROM product_images WHERE product_id=?",
            String.class, id).stream().anyMatch(this::media), true);
        add(checks, "specs", "Thông số kỹ thuật", exists("SELECT COUNT(*) FROM product_attribute_values WHERE product_id=? AND TRIM(attribute_value)<>''",
            id), true);
        add(checks, "editorial", "Nội dung chi tiết đã lưu", details, false);
        add(checks, "faq", "FAQ", faq, false);
        add(checks, "audio", "Âm thanh nghe thử", text(p.get("audio_demo_url")), false);
        add(checks, "warranty", "Thông tin bảo hành", p.get("warranty_months") instanceof Number n && n.intValue() > 0,
            false);
        long done = checks.stream().filter(x -> Boolean.TRUE.equals(x.get("complete"))).count();
        boolean ready = checks.stream().noneMatch(x -> Boolean.TRUE.equals(x.get("required")) && !Boolean.TRUE.equals(x.get("complete")));
        return Map.of("checks", checks, "completed", done, "total", checks.size(), "publishable", ready);
    }

    private static boolean truth(Object o) {
        return Boolean.TRUE.equals(o) || o instanceof Number n && n.intValue() == 1;
    }

    private static void add(List<Map<String, Object>> list, String key, String label, boolean done, boolean required) {
        list.add(Map.of("key", key, "label", label, "complete", done, "required", required));
    }

    public Map<String, Object> overview(String query, String filter, int page, int size) {
        String q = CatalogText.normalize(query);
        var result = new ArrayList<Map<String, Object>>();
        long full = 0, missing = 0, blocked = 0;
        for (var p : db.queryForList("SELECT id,name,sku_code,main_image_url,is_active FROM products ORDER BY id DESC")) {
            if (!q.isBlank() && CatalogText.score(q, p.get("name") + " " + p.get("sku_code")) < 0)
                continue;
            long id = ((Number) p.get("id")).longValue();
            var c = check(id);
            String state = !Boolean.TRUE.equals(c.get("publishable")) ? "BLOCKED" : Objects.equals(c.get("completed"),
                8L) ? "FULL" : "MISSING";
            if (state.equals("FULL"))
                full++;
            else if (state.equals("BLOCKED"))
                blocked++;
            else
                missing++;
            if (filter != null && !filter.isBlank() && !state.equals(filter))
                continue;
            var row = new LinkedHashMap<String, Object>(p);
            row.putAll(c);
            row.put("state", state);
            result.add(row);
        }
        int limit = Math.max(1, Math.min(size, 50));
        int pages = (result.size() + limit - 1) / limit;
        int index = Math.max(0, Math.min(page, Math.max(0, pages - 1)));
        int from = index * limit;
        return Map.of("full", full, "missing", missing, "blocked", blocked, "content", result.subList(from,
            Math.min(result.size(), from + limit)), "totalElements", result.size(), "totalPages", pages, "number",
            index);
    }

    public void requirePublishable(long id) {
        if (!Boolean.TRUE.equals(check(id).get("publishable")))
            throw ErrorUtil.bad("Chưa đủ thông tin bắt buộc để mở bán. Kiểm tra Chất lượng Catalog trước.");
    }
}
