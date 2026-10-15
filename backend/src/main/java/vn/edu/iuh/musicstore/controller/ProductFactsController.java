package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.repository.ProductRepository;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ProductFactsController {
    private final JdbcTemplate db;
    private final ProductRepository products;
    public ProductFactsController(JdbcTemplate db, ProductRepository products) {
        this.db = db;
        this.products = products;
    }

    private void exists(Long id, boolean visible) {
        (visible ? products.findVisibleById(id) : products.findById(id)).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy sản phẩm"));
    }

    private Map<String, Object> facts(Long id, boolean visible) {
        exists(id, visible);
        var rows = db.queryForList("SELECT dimensions,weight_kg,box_contents,manual_url,video_url,recording_url,source_url,shipping_note FROM product_verified_facts WHERE product_id=?",
            id);
        var variants = db.queryForList("SELECT v.id,v.variant_name,v.color,f.image_url,f.source_url FROM product_variants v LEFT JOIN variant_verified_photos f ON f.variant_id=v.id WHERE v.product_id=?"
            + (visible ? " AND v.is_active=1" : "") + " ORDER BY v.id", id);
        return Map.of("facts", rows.isEmpty() ? Map.of() : rows.get(0), "variants", variants);
    }

    @GetMapping("/catalog/products/{id}/facts")
    public Object publicFacts(@PathVariable Long id) {
        return facts(id, true);
    }

    @GetMapping("/admin/product-facts/{id}")
    public Object adminFacts(@PathVariable Long id) {
        return facts(id, false);
    }

    public record Facts(String dimensions, java.math.BigDecimal weightKg, String boxContents, String manualUrl,
        String videoUrl, String recordingUrl, String sourceUrl, String shippingNote) {}

    public record Photo(String imageUrl, String sourceUrl) {}

    private String text(String s, int max) {
        if (s == null || s.isBlank())
            return null;
        if (s.length() > max)
            throw ErrorUtil.bad("Nội dung vượt quá " + max + " ký tự");
        return s.trim();
    }

    private String url(String s) {
        s = text(s, 1000);
        if (s == null)
            return null;
        try {
            var u = java.net.URI.create(s);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getHost() == null || u.getUserInfo() != null)
                throw new IllegalArgumentException();
            return s;
        } catch (IllegalArgumentException e) {
            throw ErrorUtil.bad("Chỉ chấp nhận URL HTTPS hợp lệ");
        }
    }

    @PutMapping("/admin/product-facts/{id}")
    @Transactional
    public Object save(@PathVariable Long id, @RequestBody Facts r) {
        exists(id, false);
        if (r == null)
            throw ErrorUtil.bad("Thiếu dữ liệu");
        String source = url(r.sourceUrl());
        if ((r.dimensions() != null && !r.dimensions().isBlank() || r.weightKg() != null || r.boxContents() != null
            && !r.boxContents().isBlank() || r.recordingUrl() != null && !r.recordingUrl().isBlank()) && source == null)
            throw ErrorUtil.bad("Cần nguồn kiểm chứng thông số, phụ kiện và âm thanh thật");
        if (r.weightKg() != null && (r.weightKg().signum() <= 0 || r.weightKg().compareTo(new java.math.BigDecimal("10000")) > 0))
            throw ErrorUtil.bad("Khối lượng không hợp lệ");
        db.update("INSERT INTO product_verified_facts(product_id,dimensions,weight_kg,box_contents,manual_url,video_url,recording_url,source_url,shipping_note) VALUES(?,?,?,?,?,?,?,?,?) ON DUPLICATE KEY UPDATE dimensions=VALUES(dimensions),weight_kg=VALUES(weight_kg),box_contents=VALUES(box_contents),manual_url=VALUES(manual_url),video_url=VALUES(video_url),recording_url=VALUES(recording_url),source_url=VALUES(source_url),shipping_note=VALUES(shipping_note)",
            id, text(r.dimensions(), 300), r.weightKg(), text(r.boxContents(), 2000), url(r.manualUrl()), url(r.videoUrl()),
            url(r.recordingUrl()), source, text(r.shippingNote(), 1000));
        return facts(id, false);
    }

    @PutMapping("/admin/variant-photos/{id}")
    @Transactional
    public void photo(@PathVariable Long id, @RequestBody Photo r) {
        if (r == null)
            throw ErrorUtil.bad("Thiếu dữ liệu");
        if (db.queryForObject("SELECT COUNT(*) FROM product_variants WHERE id=?", Integer.class, id) != 1)
            throw ErrorUtil.notFound("Không tìm thấy biến thể");
        String image = url(r.imageUrl()), source = url(r.sourceUrl());
        if (image == null) {
            db.update("DELETE FROM variant_verified_photos WHERE variant_id=?", id);
            return;
        }
        if (source == null)
            throw ErrorUtil.bad("Cần nguồn ảnh đúng màu/model");
        db.update("INSERT INTO variant_verified_photos(variant_id,image_url,source_url) VALUES(?,?,?) ON DUPLICATE KEY UPDATE image_url=VALUES(image_url),source_url=VALUES(source_url)",
            id, image, source);
    }
}
