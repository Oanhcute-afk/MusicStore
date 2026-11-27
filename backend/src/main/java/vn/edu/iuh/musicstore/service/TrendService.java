package vn.edu.iuh.musicstore.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.Product;
import vn.edu.iuh.musicstore.repository.ProductRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Metrics come from MariaDB, not the generative model. */
@Service
public class TrendService {
    private final JdbcTemplate db;
    private final ProductRepository products;
    private final CatalogService catalog;
    private final int windowDays;
    private final int minimumViews;
    public TrendService(JdbcTemplate db, ProductRepository products, CatalogService catalog,
    @Value("${app.trend.window-days:30}") int windowDays,
    @Value("${app.trend.minimum-views:500}") int minimumViews) {
        this.db = db;
        this.products = products;
        this.catalog = catalog;
        this.windowDays = Math.max(1, Math.min(windowDays, 365));
        this.minimumViews = Math.max(1, minimumViews);
    }

    public int windowDays() {
        return windowDays;
    }

    public int minimumViews() {
        return minimumViews;
    }

    @Transactional
    public Map<String, Object> recordView(Long productId, String visitorId) {
        Product product = products.findById(productId)
            .filter(catalog::isVisible)
            .orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy nhạc cụ"));
        try {
            UUID.fromString(visitorId);
        } catch (RuntimeException ex) {
            throw ErrorUtil.bad("Thiếu mã lượt xem hợp lệ (UUID)");
        }
        // Fix logic: luôn băm SHA-256 cho visitorId trước khi lưu xuống DB, tuyệt đối không lưu trực tiếp mã định danh thô của trình duyệt
        String hash = sha256(visitorId);
        int inserted = db.update("INSERT IGNORE INTO product_views(product_id, visitor_token, viewed_on) VALUES (?, ?, CURDATE())",
            product.getId(), hash);
        Map<String, Object> stats = new LinkedHashMap<>(summary(productId));
        stats.put("recorded", inserted == 1);
        return stats;
    }

    private String sha256(String raw) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                .digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    public List<Map<String, Object>> hot(int limit) {
        return list("views", limit);
    }

    public List<Map<String, Object>> bestSellers(int limit) {
        return list("sold", limit);
    }

    private List<Map<String, Object>> list(String orderBy, int limit) {
        // Both metrics are from the same rolling interval. Only DELIVERED counts as sold.
        String order = "views".equals(orderBy) ? "views30d" : "sold30d";
        // Fix logic: khi tính số lượng bán chạy (sold30d) phải trừ đi oi.refunded_quantity để không tính nhầm hàng đã hoàn trả
        String sql = """
                SELECT p.id AS product_id,
                       COALESCE(v.view_count, 0) AS views30d,
                       COALESCE(s.sold_count, 0) AS sold30d
                FROM products p
                JOIN categories c ON c.id=p.category_id AND c.is_active=1
                LEFT JOIN brands b ON b.id=p.brand_id
                LEFT JOIN (
                    SELECT product_id, COUNT(*) AS view_count
                    FROM product_views
                    WHERE viewed_on >= DATE_SUB(CURDATE(), INTERVAL ? DAY)
                    GROUP BY product_id
                ) v ON v.product_id = p.id
                LEFT JOIN (
                    SELECT pv.product_id, SUM(oi.quantity-oi.refunded_quantity) AS sold_count
                    FROM orders o JOIN order_items oi ON oi.order_id = o.id
                    JOIN product_variants pv ON pv.id = oi.variant_id
                    WHERE o.status = 'DELIVERED'
                      AND o.completed_at >= DATE_SUB(NOW(), INTERVAL ? DAY)
                    GROUP BY pv.product_id
                ) s ON s.product_id = p.id
                WHERE p.is_active = TRUE AND (p.brand_id IS NULL OR b.is_active=1)
                """
            + ("views".equals(orderBy)
            ? " AND COALESCE(v.view_count, 0) > 0" : " AND COALESCE(s.sold_count, 0) > 0")
            + " ORDER BY " + order + " DESC, p.id ASC LIMIT ?";
        List<Map<String, Object>> data = db.queryForList(sql, windowDays - 1, windowDays, Math.max(1, Math.min(limit,
            12)));
        List<Map<String, Object>> results = new ArrayList<>();
        int rank = 1;
        for (Map<String, Object> row : data) {
            long id = ((Number) row.get("product_id")).longValue();
            Product product = products.findById(id).orElse(null);
            if (!catalog.isVisible(product))
                continue;
            int views = ((Number) row.get("views30d")).intValue();
            int sold = ((Number) row.get("sold30d")).intValue();
            Map<String, Object> item = new LinkedHashMap<>(catalog.summary(product));
            item.put("views30d", views);
            item.put("sold30d", sold);
            item.put("hotTrend", views >= minimumViews);
            item.put("bestSeller", sold > 0 && "sold".equals(orderBy) && rank <= 5);
            item.put("rank", rank++);
            results.add(item);
        }
        return results;
    }

    public Map<String, Object> summary(Long productId) {
        products.findById(productId).filter(catalog::isVisible).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy nhạc cụ"));
        String sql = """
                SELECT (SELECT COUNT(*) FROM product_views
                        WHERE product_id = ? AND viewed_on >= DATE_SUB(CURDATE(), INTERVAL ? DAY)) AS views30d,
                       (SELECT COALESCE(SUM(oi.quantity-oi.refunded_quantity), 0)
                        FROM order_items oi JOIN orders o ON o.id = oi.order_id
                        JOIN product_variants v ON v.id = oi.variant_id
                        WHERE v.product_id = ? AND o.status = 'DELIVERED'
                          AND o.completed_at >= DATE_SUB(NOW(), INTERVAL ? DAY)) AS sold30d
                """;
        Map<String, Object> row = db.queryForMap(sql, productId, windowDays - 1, productId, windowDays);
        long views = ((Number) row.get("views30d")).longValue();
        long sold = ((Number) row.get("sold30d")).longValue();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("productId", productId);
        result.put("views30d", views);
        result.put("sold30d", sold);
        result.put("hotTrend", views >= minimumViews);
        result.put("bestSeller", sold > 0 && bestSellers(5).stream()
            .anyMatch(item -> productId.equals(item.get("id"))));
        result.put("windowDays", windowDays);
        result.put("minimumViews", minimumViews);
        return result;
    }
}
