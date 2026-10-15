package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.dto.ReviewRequest;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.service.*;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
    private final ReviewRepository reviews;
    private final OrderItemRepository lines;
    private final OrderRepository orders;
    private final ProductVariantRepository variants;
    private final CurrentUser current;
    private final BehaviorTrackingService behavior;
    public ReviewController(ReviewRepository reviews, OrderItemRepository lines, OrderRepository orders, ProductVariantRepository variants,
        CurrentUser current, BehaviorTrackingService behavior) {
        this.reviews = reviews;
        this.lines = lines;
        this.orders = orders;
        this.variants = variants;
        this.current = current;
        this.behavior = behavior;
    }

    @GetMapping("/product/{id}")
    public Object product(@PathVariable Long id) {
        User viewer = current.optional();
        Long viewerId = viewer != null && "CUSTOMER".equals(viewer.getRole()) ? viewer.getId() : null;
        return jdbc.query("SELECT r.id,r.customer_id,u.full_name,r.rating,r.content,r.image_url,r.created_at,r.updated_at,r.staff_reply,r.replied_at "
            + "FROM reviews r JOIN users u ON u.id=r.customer_id WHERE r.product_id=? AND r.is_visible=TRUE ORDER BY r.created_at DESC,r.id DESC",
        (rs, n) -> {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", rs.getLong("id"));
            String name = rs.getString("full_name");
            result.put("customerName", name == null || name.isBlank() ? "Khách hàng MusicStore" : name);
            result.put("mine", Objects.equals(viewerId, rs.getLong("customer_id")));
            result.put("rating", rs.getInt("rating"));
            result.put("content", rs.getString("content"));
            result.put("imageUrl", rs.getString("image_url"));
            result.put("createdAt", rs.getTimestamp("created_at").toLocalDateTime());
            var updated = rs.getTimestamp("updated_at");
            result.put("updatedAt", updated == null ? null : updated.toLocalDateTime());
            result.put("staffReply", rs.getString("staff_reply"));
            var replied = rs.getTimestamp("replied_at");
            result.put("repliedAt", replied == null ? null : replied.toLocalDateTime());
            return result;
        }, id);
    }

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @DeleteMapping("/{id}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable Long id) {
        User u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        // Locate the order without exposing whether somebody else's review exists.
        var ids = jdbc.queryForList("SELECT oi.order_id FROM reviews r JOIN order_items oi ON oi.id=r.order_item_id WHERE r.id=? AND r.customer_id=?",
            Long.class, id, u.getId());
        if (ids.isEmpty())
            throw ErrorUtil.notFound("Không tìm thấy đánh giá của bạn");
        Order order = orders.lockById(ids.get(0)).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
        if (!u.getId().equals(order.getCustomerId()))
            throw ErrorUtil.forbidden();
        // Do not let deletion + re-creation bypass staff moderation of a hidden review.
        var visible = jdbc.queryForList("SELECT is_visible FROM reviews WHERE id=? AND customer_id=? FOR UPDATE",
            Boolean.class, id, u.getId());
        if (visible.isEmpty())
            throw ErrorUtil.notFound("Không tìm thấy đánh giá của bạn");
        if (!Boolean.TRUE.equals(visible.get(0)))
            throw ErrorUtil.bad("Đánh giá đang được kiểm duyệt; vui lòng liên hệ hỗ trợ");
        jdbc.update("DELETE FROM reviews WHERE id=? AND customer_id=?", id, u.getId());
        // review_image_data is deleted by the existing ON DELETE CASCADE foreign key.
    }

    @GetMapping("/images/{id}")
    public org.springframework.http.ResponseEntity<byte[]> image(@PathVariable Long id) {
        return jdbc.query("SELECT i.image_bytes FROM review_image_data i JOIN reviews r ON r.id=i.review_id WHERE r.id=? AND r.is_visible=TRUE",
        (rs, n) -> rs.getBytes(1), id).stream().findFirst()
            .map(bytes -> org.springframework.http.ResponseEntity.ok().contentType(org.springframework.http.MediaType.IMAGE_JPEG)
            .header("X-Content-Type-Options", "nosniff").cacheControl(org.springframework.http.CacheControl.noStore())
            .body(bytes))
            .orElseGet(() -> org.springframework.http.ResponseEntity.notFound().build());
    }

    @GetMapping("/mine/order/{id}")
    public Object mine(@PathVariable Long id) {
        User u = current.get();
        if (!"CUSTOMER".equals(u.getRole()) || orders.findByIdAndCustomerId(id, u.getId()).isEmpty())
            throw ErrorUtil.forbidden();
        return lines.findByOrderId(id).stream().map(x -> reviews.findByOrderItemId(x.getId())).flatMap(Optional::stream)
            .toList();
    }

    @PostMapping(consumes = "multipart/form-data")
    @Transactional
    public Object upload(@RequestParam Long orderItemId, @RequestParam Integer rating, @RequestParam(defaultValue = "") String content,
    @RequestParam(required = false) org.springframework.web.multipart.MultipartFile image,
    @RequestHeader(value = "X-Guest-Token", required = false) String guest,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        byte[] photo = image == null || image.isEmpty() ? null : ReviewPhoto.decode(image);
        Review r = (Review) save(new ReviewRequest(orderItemId, rating, content, null), guest, consent);
        if (photo != null) {
            jdbc.update("INSERT INTO review_image_data(review_id,image_bytes) VALUES(?,?) ON DUPLICATE KEY UPDATE image_bytes=VALUES(image_bytes)",
                r.getId(), photo);
            r.setImageUrl("/api/reviews/images/" + r.getId());
            reviews.save(r);
        }
        return r;
    }

    @PostMapping(consumes = "application/json")
    @Transactional
    public Object save(@RequestBody ReviewRequest form,
    @RequestHeader(value = "X-Guest-Token", required = false) String guest,
    @RequestHeader(value = "X-Analytics-Consent", required = false) String consent) {
        User u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        if (form.orderItemId() == null || (form.content() != null && form.content().length() > 1500))
            throw ErrorUtil.bad("Thông tin đánh giá không hợp lệ");
        if (form.imageUrl() != null && !form.imageUrl().isBlank())
            throw ErrorUtil.bad("Vui lòng chọn tệp ảnh thay vì nhập URL");
        if (form.rating() == null || form.rating() < 1 || form.rating() > 5)
            throw ErrorUtil.bad("Số sao từ 1-5");
        OrderItem item = lines.findById(form.orderItemId()).orElseThrow(() -> ErrorUtil.notFound("Không có sản phẩm trong đơn"));
        Order order = orders.lockById(item.getOrderId()).orElseThrow(() -> ErrorUtil.notFound("Đơn không tồn tại"));
        if (!order.getCustomerId().equals(u.getId()) || !"DELIVERED".equals(order.getStatus()))
            throw ErrorUtil.bad("Chỉ đánh giá sản phẩm đã giao thành công");
        if (item.getRefundedQuantity() >= item.getQuantity())
            throw ErrorUtil.bad("Sản phẩm đã hoàn tiền toàn bộ");
        var v = variants.findById(item.getVariantId()).orElseThrow(() -> ErrorUtil.notFound("Sản phẩm không tồn tại"));
        // Lock review against concurrent moderator visibility changes before editing.
        Review r = reviews.lockByOrderItemId(item.getId()).orElseGet(Review::new);
        if (r.getId() != null && !Boolean.TRUE.equals(r.getIsVisible()))
            throw ErrorUtil.bad("Đánh giá đang bị ẩn; không thể chỉnh sửa hoặc viết lại. Vui lòng liên hệ hỗ trợ.");
        r.setOrderItemId(item.getId());
        r.setProductId(v.getProductId());
        r.setCustomerId(u.getId());
        r.setRating(form.rating().byteValue());
        r.setContent(form.content());
        // Giữ ảnh cũ khi chỉ cập nhật nội dung hoặc sao.
        if (r.getId() == null)
            r.setIsVisible(true);
        if (r.getCreatedAt() == null)
            r.setCreatedAt(LocalDateTime.now());
        r.setUpdatedAt(LocalDateTime.now());
        Review saved = reviews.save(r);
        behavior.record("REVIEW_CREATED", v.getProductId(), 1, null, guest, consent);
        return saved;
    }
}
