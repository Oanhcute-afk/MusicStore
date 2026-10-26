package vn.edu.iuh.musicstore.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** Notifications are stored in MariaDB; no SMS/email provider is claimed. */
@Service
public class CustomerNotificationService {
    private final JdbcTemplate jdbc;
    private final CurrentUser current;
    public CustomerNotificationService(JdbcTemplate jdbc, CurrentUser current) {
        this.jdbc = jdbc;
        this.current = current;
    }

    public void send(Long userId, Long orderId, String title, String message) {
        String t = title.toLowerCase(Locale.ROOT);
        String type = t.matches(".*(khiếu nại|hồ sơ|bảo hành|đổi trả|yêu cầu đã hoàn tất|kết quả xử lý yêu cầu|kiểm tra sản phẩm|tiếp nhận yêu cầu).*")
            ? "CASE" : orderId != null ? "ORDER" : t.matches(".*(ưu đãi|khuyến mãi|giảm giá|voucher|coupon).*")
            ? "PROMO" : "OTHER";
        jdbc.update("INSERT INTO customer_notifications(user_id,order_id,title,message,notification_type) VALUES(?,?,?,?,?)",
            userId, orderId, title, message, type);
    }

    /** Persist a separate notification for each active employee. */
    public void staffNotice(Long orderId, String tab, Long targetId, String title, String message, String... roles) {
        for (String role : roles) {
            jdbc.update("""
                INSERT INTO customer_notifications(user_id,order_id,title,message,notification_type,target_tab,target_id)
                SELECT id,?,?,?, ?,?,? FROM users WHERE role=? AND is_active=1
                """, orderId, title, message, orderId == null ? "OTHER" : "ORDER", tab, targetId, role);
        }
    }

    public void employeeNotice(Long userId, Long orderId, String tab, Long targetId, String title, String message) {
        if (userId == null) return;
        jdbc.update("""
            INSERT INTO customer_notifications(user_id,order_id,title,message,notification_type,target_tab,target_id)
            SELECT id,?,?,?,'ORDER',?,? FROM users WHERE id=? AND is_active=1 AND role IN ('STAFF','STAFF_LEADER','ADMIN')
            """, orderId, title, message, tab, targetId, userId);
    }

    public List<Map<String, Object>> mine() {
        Long userId = current.get().getId();
        return jdbc.queryForList("SELECT id,order_id,title,message,created_at,read_at,notification_type,target_tab,target_id FROM customer_notifications "
            + "WHERE user_id=? ORDER BY created_at DESC, id DESC LIMIT 100", userId);
    }

    public Map<String, Object> summary() {
        Long id = current.get().getId();
        return Map.of("items", mine(), "unread", jdbc.queryForObject("SELECT COUNT(*) FROM customer_notifications WHERE user_id=? AND read_at IS NULL",
            Long.class, id));
    }

    public Object page(String type, boolean unread, int page, int size) {
        long user = current.get().getId();
        size = Math.max(1, Math.min(50, size));
        page = Math.max(0, page);
        String where = " WHERE user_id=?";
        List<Object> args = new ArrayList<>();
        args.add(user);
        if (!"ALL".equals(type)) {
            if (!Set.of("ORDER", "CASE", "PROMO", "OTHER").contains(type))
                throw ErrorUtil.bad("Loại thông báo không hợp lệ");
            where += " AND notification_type=?";
            args.add(type);
        }
        if (unread)
            where += " AND read_at IS NULL";
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM customer_notifications" + where, Long.class,
            args.toArray());
        args.add(size);
        args.add((long) page * size);
        return Map.of("items", jdbc.queryForList("SELECT id,order_id,title,message,created_at,read_at,notification_type,target_tab,target_id FROM customer_notifications"
            + where + " ORDER BY created_at DESC,id DESC LIMIT ? OFFSET ?", args.toArray()), "total", total,
            "unread", jdbc.queryForObject("SELECT COUNT(*) FROM customer_notifications WHERE user_id=? AND read_at IS NULL",
            Long.class, user));
    }

    @Transactional
    public void markAll() {
        jdbc.update("UPDATE customer_notifications SET read_at=CURRENT_TIMESTAMP(6) WHERE user_id=? AND read_at IS NULL",
            current.get().getId());
    }

    @Transactional
    public void markRead(Long id) {
        jdbc.update("UPDATE customer_notifications SET read_at=COALESCE(read_at,CURRENT_TIMESTAMP(6)) "
            + "WHERE id=? AND user_id=?", id, current.get().getId());
    }
}
