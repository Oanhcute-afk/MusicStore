package vn.edu.iuh.musicstore.controller;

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
    public CommentController(ProductCommentRepository comments, ProductRepository products, CurrentUser current) {
        this.comments = comments;
        this.products = products;
        this.current = current;
    }

    @GetMapping("/product/{id}")
    public Object list(@PathVariable Long id) {
        return comments.findByProductIdAndIsVisibleTrueOrderByCreatedAtAsc(id);
    }

    public record Form(Long productId, Long parentId, String content) {}

    @PostMapping
    @Transactional
    public Object create(@RequestBody Form f) {
        User u = current.get();
        if (f == null || f.productId() == null)
            throw ErrorUtil.bad("Thiếu sản phẩm cần bình luận");
        if (f.content() == null || f.content().isBlank())
            throw ErrorUtil.bad("Bình luận trống");
        String content = f.content().trim();
        if (content.length() > MAX_CONTENT_LENGTH)
            throw ErrorUtil.bad("Bình luận tối đa " + MAX_CONTENT_LENGTH + " ký tự");
        products.findById(f.productId()).orElseThrow(() -> ErrorUtil.notFound("Nhạc cụ không tồn tại"));
        if (f.parentId() != null) {
            ProductComment parent = comments.findById(f.parentId()).orElseThrow(() -> ErrorUtil.bad("Bình luận cha không tồn tại"));
            if (!parent.getProductId().equals(f.productId()))
                throw ErrorUtil.bad("Không đúng sản phẩm");
        }
        ProductComment c = new ProductComment();
        c.setProductId(f.productId());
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
