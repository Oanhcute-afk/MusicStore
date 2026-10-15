package vn.edu.iuh.musicstore.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.repository.ProductRepository;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ProductEditorialController {
    private final JdbcTemplate db;
    private final ProductRepository products;
    private final ObjectMapper mapper;

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;
    public ProductEditorialController(JdbcTemplate db, ProductRepository products, ObjectMapper mapper) {
        this.db = db;
        this.products = products;
        this.mapper = mapper;
    }

    public record Editorial(String intro, String quick, List<String> highlights, List<List<String>> audience,
        List<String> experience, String technicalNote, List<List<String>> explain, List<String> pros, List<String> cons,
        List<String> extras, List<List<String>> faq) {}

    private void exists(Long id, boolean active) {
        (active ? products.findVisibleById(id) : products.findById(id)).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy sản phẩm"));
    }

    private Object get(Long id) {
        var rows = db.queryForList("SELECT content_json FROM product_editorials WHERE product_id=?", String.class,
            id);
        if (rows.isEmpty())
            return Map.of("configured", false);
        try {
            return Map.of("configured", true, "content", mapper.readValue(rows.get(0), Editorial.class));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalStateException("Invalid editorial data", e);
        }
    }

    @GetMapping("/catalog/products/{id}/editorial")
    public Object publicContent(@PathVariable Long id) {
        exists(id, true);
        return get(id);
    }

    @GetMapping("/admin/editorials/{id}")
    public Object adminContent(@PathVariable Long id) {
        exists(id, false);
        return get(id);
    }

    private String text(String s, int max) {
        if (s == null || s.trim().isEmpty() || s.length() > max)
            throw ErrorUtil.bad("Nội dung bắt buộc, tối đa " + max + " ký tự");
        return s.trim();
    }

    private List<String> strings(List<String> values) {
        if (values == null || values.isEmpty() || values.size() > 20)
            throw ErrorUtil.bad("Mỗi mục cần 1–20 nội dung");
        return values.stream().map(s -> text(s, 2000)).toList();
    }

    private List<List<String>> pairs(List<List<String>> values) {
        if (values == null || values.isEmpty() || values.size() > 20)
            throw ErrorUtil.bad("Mỗi mục cần 1–20 cặp nội dung");
        return values.stream().map(v -> {
            if (v == null || v.size() != 2)
                throw ErrorUtil.bad("Mỗi cặp cần tiêu đề và nội dung");
            return List.of(text(v.get(0), 500), text(v.get(1), 2000));
        }).toList();
    }

    @PutMapping("/admin/editorials/{id}")
    @Transactional
    public Object save(@PathVariable Long id, @RequestBody Editorial e) {
        exists(id, false);
        if (e == null)
            throw ErrorUtil.bad("Thiếu nội dung");
        String note = e.technicalNote() == null ? "" : e.technicalNote().trim();
        if (note.length() > 2000)
            throw ErrorUtil.bad("Ghi chú kỹ thuật tối đa 2000 ký tự");
        Editorial normalized = new Editorial(text(e.intro(), 2000), text(e.quick(), 2000), strings(e.highlights()),
            pairs(e.audience()), strings(e.experience()), note, pairs(e.explain()), strings(e.pros()), strings(e.cons()),
            strings(e.extras()), pairs(e.faq()));
        try {
            String json = mapper.writeValueAsString(normalized);
            if (json.length() > 120000)
                throw ErrorUtil.bad("Nội dung quá dài");
            List<String> search = new ArrayList<>();
            search.add(normalized.intro());
            search.add(normalized.quick());
            search.addAll(normalized.highlights());
            normalized.audience().forEach(search::addAll);
            search.addAll(normalized.experience());
            search.add(note);
            normalized.explain().forEach(search::addAll);
            search.addAll(normalized.pros());
            search.addAll(normalized.cons());
            search.addAll(normalized.extras());
            normalized.faq().forEach(search::addAll);
            String content = String.join("; ", search);
            content = content.substring(0, Math.min(6000, content.length()));
            var prior = db.queryForList("SELECT content_json FROM product_editorials WHERE product_id=?", String.class,
                id);
            db.update("INSERT INTO product_editorials(product_id,content_json,search_text) VALUES(?,?,?) ON DUPLICATE KEY UPDATE content_json=VALUES(content_json),search_text=VALUES(search_text),updated_at=CURRENT_TIMESTAMP(6)",
                id, json, content);
            audit.record("EDITORIAL_SAVE", "products", id, Map.of("configured", !prior.isEmpty()), Map.of("configured",
                true, "contentChanged", prior.isEmpty() || !prior.get(0).equals(json)));
            return Map.of("configured", true, "content", normalized);
        } catch (com.fasterxml.jackson.core.JsonProcessingException ex) {
            throw ErrorUtil.bad("Không thể lưu nội dung");
        }
    }
}
