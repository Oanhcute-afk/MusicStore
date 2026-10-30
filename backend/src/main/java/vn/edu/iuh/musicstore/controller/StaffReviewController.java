package vn.edu.iuh.musicstore.controller;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.ReviewRepository;
import vn.edu.iuh.musicstore.service.CurrentUser;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/staff/reviews")
public class StaffReviewController {
    private static final Set<String> VISIBILITY_ROLES = Set.of("ADMIN", "STAFF_LEADER");
    private static final Set<String> REPLY_ROLES = Set.of("STAFF", "STAFF_LEADER", "ADMIN");
    private static final int MAX_REPLY_LENGTH = 2000;

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.AuditLog audit;
    private final ReviewRepository reviews;
    private final CurrentUser current;
    public StaffReviewController(ReviewRepository reviews, CurrentUser current) {
        this.reviews = reviews;
        this.current = current;
    }

    @GetMapping
    public Object all() {
        return reviews.findAll();
    }

    @PutMapping("/{id}/visibility")
    @Transactional
    public Object show(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        if (!VISIBILITY_ROLES.contains(current.get().getRole()))
            throw ErrorUtil.forbidden();
        var review = reviews.lockById(id)
            .orElseThrow(() -> ErrorUtil.notFound("Đánh giá không tồn tại"));
        // Fix logic: kiểm tra body và tham số visible != null trước khi cập nhật để tránh ghi đè null vào DB hoặc NullPointerException
        if (body == null || body.get("visible") == null)
            throw ErrorUtil.bad("Thiếu trạng thái hiển thị");
        var before = audit.snapshot(review);
        review.setIsVisible(body.get("visible"));
        audit.record("VISIBILITY", "reviews", id, before, audit.snapshot(review));
        return reviews.save(review);
    }

    public record ReplyRequest(String content) {}
    // Reply once per review; another reply edits the existing store response.
    @PutMapping("/{id}/reply")
    @Transactional
    public Object reply(@PathVariable Long id, @RequestBody ReplyRequest request) {
        User staff = current.get();
        if (!Boolean.TRUE.equals(staff.getIsActive()) || !REPLY_ROLES.contains(staff.getRole())) {
            throw ErrorUtil.forbidden();
        }
        if (request == null || request.content() == null || request.content().isBlank()) {
            throw ErrorUtil.bad("Vui lòng nhập nội dung phản hồi");
        }
        String text = request.content().trim();
        if (text.length() > MAX_REPLY_LENGTH)
            throw ErrorUtil.bad("Phản hồi tối đa 2000 ký tự");
        var review = reviews.lockById(id)
            .orElseThrow(() -> ErrorUtil.notFound("Đánh giá không tồn tại"));
        // Fix logic: không cho phép staff phản hồi các đánh giá đang bị ẩn (isVisible != true) để đảm bảo đúng nghiệp vụ kiểm duyệt
        if (!Boolean.TRUE.equals(review.getIsVisible())) {
            throw ErrorUtil.bad("Không thể phản hồi đánh giá đang ẩn");
        }
        boolean hadReply = review.getStaffReply() != null && !review.getStaffReply().isBlank();
        review.setStaffReply(text);
        review.setRepliedBy(staff.getId());
        review.setRepliedAt(LocalDateTime.now());
        audit.record("REVIEW_REPLY", "reviews", id, Map.of("hasReply", hadReply), Map.of("hasReply", true,
            "replyLength", text.length()));
        return reviews.save(review);
    }
}
