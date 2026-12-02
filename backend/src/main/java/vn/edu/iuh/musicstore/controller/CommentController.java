package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.*;
import java.time.*;
import java.util.*;

@RestController
@RequestMapping("/api/comments")
public class CommentController {
    private static final int MAX_CONTENT_LENGTH = 2000;
    private final ProductCommentRepository comments;
    private final ProductRepository products;
    private final CurrentUser current;
    private final JdbcTemplate db;

    public CommentController(ProductCommentRepository comments, ProductRepository products,
                             CurrentUser current, JdbcTemplate db) {
        this.comments = comments;
        this.products = products;
        this.current = current;
        this.db = db;
    }

    @GetMapping("/product/{id}")
    public Object list(@PathVariable Long id) {
        return comments.findByProductIdAndIsVisibleTrueOrderByCreatedAtAsc(id);
    }

    @GetMapping("/staff")
    @Transactional(readOnly = true)
    public Map<String, Object> staffList(@RequestParam(required = false) Long productId,
                                         @RequestParam(defaultValue = "0") int page,
                                         @RequestParam(defaultValue = "10") int size) {
        if (!current.staff())
            throw ErrorUtil.forbidden();
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(50, size));
        boolean filterProduct = productId != null && productId > 0;
        Long totalObj = filterProduct
            ? db.queryForObject(
                "SELECT COUNT(*) FROM product_comments WHERE is_visible=1 AND parent_id IS NULL AND product_id=?",
                Long.class, productId)
            : db.queryForObject(
                "SELECT COUNT(*) FROM product_comments WHERE is_visible=1 AND parent_id IS NULL",
                Long.class);
        long total = totalObj == null ? 0L : totalObj;
        int pages = total == 0 ? 0 : (int) ((total + safeSize - 1) / safeSize);
        if (pages > 0 && safePage >= pages) {
            safePage = pages - 1;
        }
        int offset = safePage * safeSize;
        String baseSql = """
            SELECT c.id, c.product_id AS productId, p.name AS productName,
                   c.author_id AS authorId, u.full_name AS authorName, u.role AS authorRole,
                   c.parent_id AS parentId, c.content, c.is_visible AS isVisible,
                   c.created_at AS createdAt
            FROM product_comments c
            LEFT JOIN products p ON p.id = c.product_id
            LEFT JOIN users u ON u.id = c.author_id
            WHERE c.is_visible = 1
            """;
        List<Map<String, Object>> parents = filterProduct
            ? db.queryForList(baseSql + " AND c.parent_id IS NULL AND c.product_id = ? ORDER BY c.created_at DESC, c.id DESC LIMIT ? OFFSET ?",
                productId, safeSize, offset)
            : db.queryForList(baseSql + " AND c.parent_id IS NULL ORDER BY c.created_at DESC, c.id DESC LIMIT ? OFFSET ?",
                safeSize, offset);

        Map<Long, List<Map<String, Object>>> repliesByParent = new LinkedHashMap<>();
        if (!parents.isEmpty()) {
            List<Long> parentIds = parents.stream()
                .map(row -> ((Number) row.get("id")).longValue())
                .toList();
            String placeholders = String.join(",", Collections.nCopies(parentIds.size(), "?"));
            List<Map<String, Object>> childRows = db.queryForList(
                baseSql + " AND c.parent_id IN (" + placeholders + ") ORDER BY c.created_at ASC, c.id ASC",
                parentIds.toArray());
            for (Map<String, Object> child : childRows) {
                Long pid = ((Number) child.get("parentId")).longValue();
                repliesByParent.computeIfAbsent(pid, k -> new ArrayList<>()).add(child);
            }
        }

        List<Map<String, Object>> items = new ArrayList<>(parents.size());
        for (Map<String, Object> parent : parents) {
            Map<String, Object> enriched = new LinkedHashMap<>(parent);
            Long id = ((Number) parent.get("id")).longValue();
            enriched.put("replies", repliesByParent.getOrDefault(id, List.of()));
            items.add(enriched);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("total", total);
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("pages", pages);
        return result;
    }

    public record Form(Long productId, Long parentId, String content) {}

    @PostMapping
    @Transactional
    public Object create(@RequestBody Form f) {
        User u = current.get();
        if (f == null)
            throw ErrorUtil.bad("Thiếu dữ liệu bình luận");
        if (f.content() == null || f.content().isBlank())
            throw ErrorUtil.bad("Bình luận trống");
        String content = f.content().trim();
        if (content.length() > MAX_CONTENT_LENGTH)
            throw ErrorUtil.bad("Bình luận tối đa " + MAX_CONTENT_LENGTH + " ký tự");
        Long targetProductId = f.productId() != null && f.productId() > 0 ? f.productId() : null;
        if (f.parentId() != null) {
            ProductComment parent = comments.findById(f.parentId()).orElseThrow(() -> ErrorUtil.bad("Bình luận cha không tồn tại"));
            if (targetProductId == null) {
                targetProductId = parent.getProductId();
            } else if (!parent.getProductId().equals(targetProductId)) {
                throw ErrorUtil.bad("Không đúng sản phẩm");
            }
        }
        if (targetProductId == null)
            throw ErrorUtil.bad("Thiếu sản phẩm cần bình luận");
        products.findById(targetProductId).orElseThrow(() -> ErrorUtil.notFound("Nhạc cụ không tồn tại"));
        ProductComment c = new ProductComment();
        c.setProductId(targetProductId);
        c.setParentId(f.parentId());
        c.setContent(content);
        c.setAuthorId(u.getId());
        c.setIsVisible(true);
        c.setCreatedAt(LocalDateTime.now());
        return comments.save(c);
    }

    @PutMapping("/staff/{id}/visibility")
    @Transactional
    public Object moderate(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        // Fix logic: bắt buộc kiểm tra quyền staff vì đường dẫn /api/comments/staff/** không nằm dưới /api/staff/** trong SecurityConfig, thiếu dòng này khách hàng thường cũng ẩn được bình luận
        if (!current.staff())
            throw ErrorUtil.forbidden();
        if (body == null || body.get("visible") == null)
            throw ErrorUtil.bad("Thiếu trạng thái hiển thị");
        var c = comments.findById(id).orElseThrow(() -> ErrorUtil.notFound("Bình luận không tồn tại"));
        c.setIsVisible(body.get("visible"));
        return comments.save(c);
    }
}
