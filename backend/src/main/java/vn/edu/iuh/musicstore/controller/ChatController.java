package vn.edu.iuh.musicstore.controller;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import vn.edu.iuh.musicstore.model.ChatMessage;
import vn.edu.iuh.musicstore.model.User;
import vn.edu.iuh.musicstore.repository.ChatMessageRepository;
import vn.edu.iuh.musicstore.repository.UserRepository;
import vn.edu.iuh.musicstore.service.CurrentUser;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import vn.edu.iuh.musicstore.service.SupportChatEvents;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private static final Set<String> SUPPORT_ROLES = Set.of("STAFF", "STAFF_LEADER");
    private final ChatMessageRepository messages;
    private final UserRepository users;
    private final CurrentUser current;
    private final JdbcTemplate db;
    private final SupportChatEvents events;

    public ChatController(ChatMessageRepository messages, UserRepository users, CurrentUser current,
                          JdbcTemplate db, SupportChatEvents events) {
        this.messages = messages;
        this.users = users;
        this.current = current;
        this.db = db;
        this.events = events;
    }

    private boolean support(User user) {
        return Boolean.TRUE.equals(user.getIsActive()) && SUPPORT_ROLES.contains(user.getRole());
    }

    private void requireSupport(User user) {
        if (!support(user)) {
            throw ErrorUtil.forbidden();
        }
    }

    private void requireCustomer(User user) {
        if (!Boolean.TRUE.equals(user.getIsActive()) || !"CUSTOMER".equals(user.getRole())) {
            throw ErrorUtil.forbidden();
        }
    }

    private record ThreadState(Long customerId, Long staffId, String status, long round) {}

    private ThreadState state(Long customerId, boolean lock) {
        List<ThreadState> rows = db.query("""
            SELECT customer_id, assigned_staff_id, status, round_no
            FROM support_conversations WHERE customer_id=?
            """ + (lock ? " FOR UPDATE" : ""), (rs, n) -> new ThreadState(
                rs.getLong("customer_id"), rs.getObject("assigned_staff_id", Long.class),
                rs.getString("status"), rs.getLong("round_no")), customerId);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private ThreadState lockOrCreate(Long customerId) {
        db.update("""
            INSERT INTO support_conversations(customer_id, status, round_no) VALUES (?, 'WAITING', 1)
            ON DUPLICATE KEY UPDATE customer_id=customer_id
            """, customerId);
        return state(customerId, true);
    }

    private void requireOwner(ThreadState thread, Long staffId) {
        if (thread == null || !"ACTIVE".equals(thread.status()) || !Objects.equals(staffId, thread.staffId())) {
            throw ErrorUtil.forbidden();
        }
    }

    private void requireRound(ThreadState thread, Long round) {
        if (thread == null || round == null || thread.round() != round) {
            throw ErrorUtil.bad("Hội thoại đã thay đổi. Vui lòng tải lại");
        }
    }

    private Map<String, Object> describe(ThreadState thread) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("status", thread == null ? "NEW" : thread.status());
        result.put("round", thread == null ? 0L : thread.round());
        result.put("assignedStaffId", thread == null ? null : thread.staffId());
        result.put("staffName", thread == null || thread.staffId() == null ? null :
            users.findById(thread.staffId()).map(User::getFullName).orElse("Nhân viên hỗ trợ"));
        return result;
    }

    public record Message(Long customerId, Long staffId, String content, Long round, String imageBase64) {
        public Message(Long customerId, Long staffId, String content, Long round) {
            this(customerId, staffId, content, round, null);
        }
    }
    public record Round(Long round) {}
    public record Transfer(Long round, Long expectedStaffId, Long staffId, String reason) {}
    public record Rating(Long round, Integer stars, String comment) {}

    @GetMapping("/staff/transfer-options")
    public Object transferOptions() {
        User actor = current.get();
        requireSupport(actor);
        return db.queryForList("""
            SELECT u.id,u.full_name AS name,u.role FROM users u
            WHERE u.is_active=1 AND u.role IN ('STAFF','STAFF_LEADER') AND u.id<>?
            AND NOT EXISTS(SELECT 1 FROM support_conversations c WHERE c.assigned_staff_id=u.id)
            ORDER BY u.full_name,u.id
            """, actor.getId());
    }

    @PostMapping("/staff/customers/{customerId}/transfer")
    @Transactional
    public Map<String, Object> transfer(@PathVariable Long customerId, @RequestBody Transfer request) {
        User actor = current.get();
        requireSupport(actor);
        ThreadState thread = state(customerId, true);
        requireRound(thread, request.round());
        if (!"ACTIVE".equals(thread.status()) || !Objects.equals(thread.staffId(), request.expectedStaffId()))
            throw ErrorUtil.bad("Hội thoại đã đổi người phụ trách. Vui lòng tải lại");
        if (!"STAFF_LEADER".equals(actor.getRole())) requireOwner(thread, actor.getId());
        if (request.reason() == null || request.reason().isBlank() || request.reason().length() > 400)
            throw ErrorUtil.bad("Nhập lý do chuyển giao tối đa 400 ký tự");
        Long target = request.staffId();
        if (target != null) {
            if (Objects.equals(target, thread.staffId())) throw ErrorUtil.bad("Chọn người phụ trách khác");
            User user = users.findById(target).orElseThrow(() -> ErrorUtil.bad("Không tìm thấy nhân viên"));
            requireSupport(user);
        }
        String next = target == null ? "WAITING" : "ACTIVE";
        try {
            db.update("""
                UPDATE support_conversations SET assigned_staff_id=?,status=?,updated_at=NOW(6),staff_typing_until=NULL,customer_typing_until=NULL WHERE customer_id=?
                """, target, next, customerId);
        } catch (DuplicateKeyException ex) {
            throw ErrorUtil.bad("Nhân viên đã nhận một hội thoại khác");
        }
        db.update("INSERT INTO support_transfer_history(customer_id,round_no,previous_staff_id,staff_id,actor_id,reason) VALUES(?,?,?,?,?,?)",
            customerId, thread.round(), thread.staffId(), target, actor.getId(), request.reason().trim());
        if (notifications != null) {
            if (target == null) notifications.staffNotice(null, "chat", customerId, "Hội thoại được chuyển về hàng chờ", "Có hội thoại cần tiếp nhận lại", "STAFF", "STAFF_LEADER");
            else notifications.employeeNotice(target, null, "chat", customerId, "Hội thoại được chuyển giao", "Bạn có hội thoại mới được phân công");
        }
        events.changed(customerId);
        return describe(new ThreadState(customerId, target, next, thread.round()));
    }

    @GetMapping("/customer/rating")
    public Object rating(@RequestParam Long round) {
        User actor = current.get(); requireCustomer(actor);
        var rows = db.queryForList("SELECT staff_id,stars,comment FROM support_round_resolutions WHERE customer_id=? AND round_no=?", actor.getId(), round);
        return rows.isEmpty() ? Map.of("eligible", false) : Map.of("eligible", rows.get(0).get("stars") == null, "result", rows.get(0));
    }

    @PostMapping("/customer/rating")
    @Transactional
    public Object rate(@RequestBody Rating request) {
        User actor = current.get(); requireCustomer(actor);
        if (request.round() == null || request.stars() == null || request.stars() < 1 || request.stars() > 5 || (request.comment() != null && request.comment().length() > 1000))
            throw ErrorUtil.bad("Chọn từ 1 đến 5 sao, góp ý tối đa 1000 ký tự");
        int updated = db.update("UPDATE support_round_resolutions SET stars=?,comment=?,rated_at=NOW(6) WHERE customer_id=? AND round_no=? AND stars IS NULL",
            request.stars(), request.comment(), actor.getId(), request.round());
        if (updated == 0) throw ErrorUtil.bad("Lượt hỗ trợ chưa hoàn tất hoặc đã được đánh giá");
        return Map.of("rated", true);
    }

    @GetMapping("/staff/ratings")
    public Object ratings() {
        User actor = current.get();
        if (!Boolean.TRUE.equals(actor.getIsActive()) || !Set.of("STAFF_LEADER", "ADMIN").contains(actor.getRole())) throw ErrorUtil.forbidden();
        return db.queryForList("""
            SELECT r.staff_id,u.full_name AS name,COUNT(*) AS resolved_count,COUNT(r.stars) AS rated_count,AVG(r.stars) AS average_stars
            FROM support_round_resolutions r JOIN users u ON u.id=r.staff_id GROUP BY r.staff_id,u.full_name ORDER BY rated_count DESC
            """);
    }

    @org.springframework.beans.factory.annotation.Autowired
    private vn.edu.iuh.musicstore.service.CustomerNotificationService notifications;

    @GetMapping("/conversation/page")
    @Transactional(readOnly = true)
    public Object conversationPage(@RequestParam(required = false) Long customerId,
        @RequestParam(required = false) Long beforeId, @RequestParam(defaultValue = "40") int size) {
        User actor = current.get();
        boolean employee = support(actor);
        if (!employee) { requireCustomer(actor); customerId = actor.getId(); }
        else if (customerId == null) throw ErrorUtil.bad("Chọn khách hàng");
        ThreadState thread = state(customerId, false);
        if (employee) requireOwner(thread, actor.getId());
        int limit = Math.max(1, Math.min(60, size));
        var rows = new java.util.ArrayList<>(messages.page(customerId, employee ? thread.round() : null,
            beforeId == null ? Long.MAX_VALUE : beforeId, org.springframework.data.domain.PageRequest.of(0, limit + 1)));
        boolean more = rows.size() > limit;
        if (more) rows.remove(rows.size() - 1);
        java.util.Collections.reverse(rows);
        var result = describe(thread);
        result.put("messages", rows);
        result.put("hasMore", more);
        boolean typing = thread != null && "ACTIVE".equals(thread.status()) && Boolean.TRUE.equals(db.queryForObject(
            employee ? "SELECT COALESCE(customer_typing_until>NOW(6),0) FROM support_conversations WHERE customer_id=?" : "SELECT COALESCE(staff_typing_until>NOW(6),0) FROM support_conversations WHERE customer_id=?", Boolean.class, customerId));
        result.put("typing", typing);
        return result;
    }

    public record Typing(Long customerId, Long round) {}

    @PostMapping("/typing")
    @Transactional
    public void typing(@RequestBody Typing request) {
        User actor = current.get();
        boolean employee = support(actor);
        Long customerId = employee ? request.customerId() : actor.getId();
        if (!employee) requireCustomer(actor);
        if (customerId == null) return;
        ThreadState thread = state(customerId, true);
        requireRound(thread, request.round());
        if (employee) requireOwner(thread, actor.getId());
        if (!"ACTIVE".equals(thread.status())) return;
        db.update(employee ? "UPDATE support_conversations SET staff_typing_until=DATE_ADD(NOW(6),INTERVAL 6 SECOND) WHERE customer_id=?" : "UPDATE support_conversations SET customer_typing_until=DATE_ADD(NOW(6),INTERVAL 6 SECOND) WHERE customer_id=?", customerId);
        events.changed(customerId);
    }

    private boolean canViewHistory(User actor, Long customerId, Long roundNo) {
        if (customerId == null || roundNo == null) {
            return false;
        }
        Long count = "STAFF_LEADER".equals(actor.getRole())
            ? db.queryForObject("SELECT COUNT(*) FROM support_round_resolutions WHERE customer_id=? AND round_no=?",
                Long.class, customerId, roundNo)
            : db.queryForObject("SELECT COUNT(*) FROM support_round_resolutions WHERE customer_id=? AND round_no=? AND staff_id=?",
                Long.class, customerId, roundNo, actor.getId());
        return count != null && count > 0;
    }

    @GetMapping("/messages/{id}/image")
    @Transactional(readOnly = true)
    public org.springframework.http.ResponseEntity<byte[]> image(@PathVariable Long id) {
        User actor = current.get();
        ChatMessage message = messages.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không có ảnh"));
        if (support(actor)) {
            ThreadState thread = state(message.getCustomerId(), false);
            boolean activeOwner = thread != null && "ACTIVE".equals(thread.status())
                && Objects.equals(actor.getId(), thread.staffId())
                && Objects.equals(thread.round(), message.getRoundNo());
            if (!activeOwner && !canViewHistory(actor, message.getCustomerId(), message.getRoundNo())) {
                throw ErrorUtil.forbidden();
            }
        } else {
            requireCustomer(actor);
            if (!Objects.equals(actor.getId(), message.getCustomerId())) throw ErrorUtil.forbidden();
        }
        var rows = db.query("SELECT image_bytes FROM support_message_images WHERE message_id=?", (rs, n) -> rs.getBytes(1), id);
        if (rows.isEmpty()) throw ErrorUtil.notFound("Không có ảnh");
        return org.springframework.http.ResponseEntity.ok().contentType(MediaType.IMAGE_PNG)
            .header("Cache-Control", "private, no-store").header("X-Content-Type-Options", "nosniff").body(rows.get(0));
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(HttpServletResponse response) {
        User actor = current.get();
        if (!support(actor)) {
            requireCustomer(actor);
        }
        response.setHeader("Cache-Control", "no-cache, no-transform");
        response.setHeader("X-Accel-Buffering", "no");
        return events.subscribe(actor.getId(), support(actor));
    }

    @GetMapping("/conversation")
    @Transactional(readOnly = true)
    public Map<String, Object> conversation(@RequestParam(required = false) Long customerId) {
        User actor = current.get();
        if ("CUSTOMER".equals(actor.getRole())) {
            requireCustomer(actor);
            customerId = actor.getId();
        } else {
            requireSupport(actor);
            if (customerId == null) {
                throw ErrorUtil.bad("Vui lòng chọn khách hàng");
            }
        }
        ThreadState thread = state(customerId, false);
        if (support(actor)) {
            requireOwner(thread, actor.getId());
        }
        Map<String, Object> result = describe(thread);
        result.put("messages", support(actor)
            ? messages.findByCustomerIdAndRoundNoOrderBySentAtAscIdAsc(customerId, thread.round())
            : messages.findByCustomerIdOrderBySentAtAscIdAsc(customerId));
        return result;
    }

    // Keep the existing read endpoint, with the same ownership restrictions.
    @GetMapping
    @Transactional(readOnly = true)
    public Object list(@RequestParam(required = false) Long customerId) {
        return conversation(customerId).get("messages");
    }

    @PostMapping("/staff/customers/{customerId}/claim")
    @Transactional
    public Map<String, Object> claim(@PathVariable Long customerId, @RequestBody Round request) {
        User actor = current.get();
        requireSupport(actor);
        // The customer row lock and UNIQUE staff assignment enforce both sides of the claim.
        ThreadState thread = state(customerId, true);
        requireRound(thread, request.round());
        if ("ACTIVE".equals(thread.status()) && Objects.equals(actor.getId(), thread.staffId())) {
            return describe(thread);
        }
        if (!"WAITING".equals(thread.status())) {
            throw ErrorUtil.bad("Hội thoại đã được tiếp nhận hoặc đã đóng");
        }
        Long existing = db.queryForObject("SELECT COUNT(*) FROM support_conversations WHERE assigned_staff_id=?",
            Long.class, actor.getId());
        if (existing != null && existing > 0) {
            throw ErrorUtil.bad("Bạn đang hỗ trợ một khách hàng khác");
        }
        try {
            db.update("""
                UPDATE support_conversations SET assigned_staff_id=?, status='ACTIVE', updated_at=NOW(6)
                WHERE customer_id=?
                """, actor.getId(), customerId);
        } catch (DuplicateKeyException ex) {
            throw ErrorUtil.bad("Bạn đang hỗ trợ một khách hàng khác");
        }
        events.changed(customerId);
        return describe(new ThreadState(customerId, actor.getId(), "ACTIVE", thread.round()));
    }

    @PostMapping
    @Transactional
    public ChatMessage send(@RequestBody Message request) {
        User actor = current.get();
        if (request == null || ((request.content() == null || request.content().isBlank()) && (request.imageBase64() == null || request.imageBase64().isBlank()))) {
            throw ErrorUtil.bad("Tin nhắn không được để trống");
        }
        String content = Objects.toString(request.content(), "").trim();
        if (content.length() > 3000) {
            throw ErrorUtil.bad("Tin nhắn tối đa 3000 ký tự");
        }
        Long customerId;
        ThreadState thread;
        if ("CUSTOMER".equals(actor.getRole())) {
            requireCustomer(actor);
            customerId = actor.getId();
            thread = lockOrCreate(customerId);
            // Round 0 is valid only for the first conversation before a staff claim.
            if (!(Long.valueOf(0).equals(request.round()) && thread.round() == 1 && "WAITING".equals(thread.status()))) {
                requireRound(thread, request.round());
            }
            if ("RESOLVED".equals(thread.status())) {
                throw ErrorUtil.bad("Hội thoại đã đóng. Vui lòng mở lại trước khi gửi tin");
            }
        } else {
            requireSupport(actor);
            customerId = request.customerId();
            if (customerId == null) {
                throw ErrorUtil.bad("Vui lòng chọn khách hàng");
            }
            thread = state(customerId, true);
            requireOwner(thread, actor.getId());
            requireRound(thread, request.round());
        }
        byte[] image = vn.edu.iuh.musicstore.service.SupportImage.decode(request.imageBase64());
        if (image == null && content.isBlank()) throw ErrorUtil.bad("Tin nhắn không được để trống");
        ChatMessage message = new ChatMessage();
        message.setHasImage(image != null);
        message.setCustomerId(customerId);
        message.setStaffId(thread.staffId());
        message.setSenderId(actor.getId());
        message.setRoundNo(thread.round());
        message.setContent(content);
        message.setIsRead(false);
        message.setSentAt(LocalDateTime.now());
        ChatMessage saved = messages.save(message);
        if (image != null) db.update("INSERT INTO support_message_images(message_id,image_bytes) VALUES(?,?)", saved.getId(), image);
        if (notifications != null && "CUSTOMER".equals(actor.getRole()) && "WAITING".equals(thread.status())) {
            int changed = db.update("UPDATE support_conversations SET notified_round=? WHERE customer_id=? AND notified_round<>?", thread.round(), customerId, thread.round());
            if (changed > 0) notifications.staffNotice(null, "chat", customerId, "Khách hàng cần hỗ trợ", "Có hội thoại đang chờ tiếp nhận", "STAFF", "STAFF_LEADER");
        }
        db.update("UPDATE support_conversations SET updated_at=NOW(6) WHERE customer_id=?", customerId);
        events.changed(customerId);
        return saved;
    }

    @PostMapping("/customer/resolve")
    @Transactional
    public Map<String, Object> resolve(@RequestBody Round request) {
        User actor = current.get();
        requireCustomer(actor);
        ThreadState thread = state(actor.getId(), true);
        requireRound(thread, request.round());
        if (!"ACTIVE".equals(thread.status())) {
            throw ErrorUtil.bad("Chỉ xác nhận đã giải quyết khi có nhân viên tiếp nhận");
        }
        db.update("INSERT IGNORE INTO support_round_resolutions(customer_id,round_no,staff_id) VALUES(?,?,?)",
            actor.getId(), thread.round(), thread.staffId());
        db.update("""
            UPDATE support_conversations SET status='RESOLVED', assigned_staff_id=NULL,
                resolved_at=NOW(6), updated_at=NOW(6) WHERE customer_id=?
            """, actor.getId());
        events.changed(actor.getId());
        return describe(new ThreadState(actor.getId(), null, "RESOLVED", thread.round()));
    }

    @PostMapping("/customer/reopen")
    @Transactional
    public Map<String, Object> reopen(@RequestBody Round request) {
        User actor = current.get();
        requireCustomer(actor);
        ThreadState thread = state(actor.getId(), true);
        requireRound(thread, request.round());
        if (!"RESOLVED".equals(thread.status())) {
            throw ErrorUtil.bad("Hội thoại chưa đóng");
        }
        db.update("""
            UPDATE support_conversations SET status='WAITING', assigned_staff_id=NULL,
                round_no=round_no+1, resolved_at=NULL, updated_at=NOW(6) WHERE customer_id=?
            """, actor.getId());
        events.changed(actor.getId());
        return describe(new ThreadState(actor.getId(), null, "WAITING", thread.round() + 1));
    }

    @GetMapping("/staff/customers")
    public List<Map<String, Object>> customers() {
        requireSupport(current.get());
        return db.queryForList("""
            SELECT c.customer_id AS id, u.full_name AS name, c.status AS status,
                c.assigned_staff_id AS assignedStaffId, s.full_name AS staffName, c.round_no AS round,
                (SELECT m.sent_at FROM chat_messages m WHERE m.customer_id=c.customer_id AND m.round_no=c.round_no ORDER BY m.id DESC LIMIT 1) AS lastMessageAt,
                CASE WHEN c.assigned_staff_id=? THEN (SELECT CASE WHEN m.has_image=1 AND m.content='' THEN '[Ảnh]' ELSE LEFT(m.content,120) END FROM chat_messages m WHERE m.customer_id=c.customer_id AND m.round_no=c.round_no ORDER BY m.id DESC LIMIT 1) ELSE NULL END AS lastMessage,
                (SELECT COUNT(*) FROM chat_messages m WHERE m.customer_id=c.customer_id
                    AND m.sender_id=m.customer_id AND m.is_read=0 AND m.round_no=c.round_no) AS unreadCount
            FROM support_conversations c JOIN users u ON u.id=c.customer_id
            LEFT JOIN users s ON s.id=c.assigned_staff_id
            WHERE u.role='CUSTOMER' AND u.is_active=1
            ORDER BY CASE c.status WHEN 'ACTIVE' THEN 0 WHEN 'WAITING' THEN 1 ELSE 2 END,
                c.updated_at DESC, c.customer_id DESC
            """, current.get().getId());
    }

    @GetMapping("/staff/history")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> staffHistory() {
        User actor = current.get();
        requireSupport(actor);
        int isLeader = "STAFF_LEADER".equals(actor.getRole()) ? 1 : 0;
        return db.queryForList("""
            SELECT r.customer_id AS customerId,
                   c.full_name AS customerName,
                   r.round_no AS round,
                   r.staff_id AS staffId,
                   s.full_name AS staffName,
                   r.resolved_at AS resolvedAt,
                   r.stars AS stars,
                   (SELECT COUNT(*) FROM chat_messages m
                    WHERE m.customer_id = r.customer_id AND m.round_no = r.round_no) AS messageCount,
                   (SELECT CASE WHEN m.has_image=1 AND m.content='' THEN '[Ảnh]' ELSE LEFT(m.content,120) END
                    FROM chat_messages m
                    WHERE m.customer_id = r.customer_id AND m.round_no = r.round_no
                    ORDER BY m.id DESC LIMIT 1) AS lastMessage,
                   (SELECT m.sent_at FROM chat_messages m
                    WHERE m.customer_id = r.customer_id AND m.round_no = r.round_no
                    ORDER BY m.id DESC LIMIT 1) AS lastMessageAt
            FROM support_round_resolutions r
            JOIN users c ON c.id = r.customer_id
            JOIN users s ON s.id = r.staff_id
            WHERE (? = 1 OR r.staff_id = ?)
            ORDER BY r.resolved_at DESC, r.round_no DESC
            LIMIT 100
            """, isLeader, actor.getId());
    }

    @GetMapping("/staff/history/{customerId}/{roundNo}")
    @Transactional(readOnly = true)
    public Map<String, Object> staffHistoryDetail(@PathVariable Long customerId, @PathVariable Long roundNo) {
        User actor = current.get();
        requireSupport(actor);
        List<Map<String, Object>> rows = db.queryForList("""
            SELECT r.customer_id AS customerId,
                   c.full_name AS customerName,
                   r.round_no AS round,
                   r.staff_id AS staffId,
                   s.full_name AS staffName,
                   r.resolved_at AS resolvedAt,
                   r.stars AS stars
            FROM support_round_resolutions r
            JOIN users c ON c.id = r.customer_id
            JOIN users s ON s.id = r.staff_id
            WHERE r.customer_id = ? AND r.round_no = ?
            """, customerId, roundNo);
        if (rows.isEmpty()) {
            throw ErrorUtil.notFound("Không tìm thấy lịch sử phiên trò chuyện");
        }
        Map<String, Object> row = rows.get(0);
        Long staffId = row.get("staffId") instanceof Number n ? n.longValue() : null;
        if (!"STAFF_LEADER".equals(actor.getRole()) && !Objects.equals(actor.getId(), staffId)) {
            throw ErrorUtil.forbidden();
        }
        Map<String, Object> result = new LinkedHashMap<>(row);
        result.put("status", "RESOLVED");
        result.put("messages", messages.findByCustomerIdAndRoundNoOrderBySentAtAscIdAsc(customerId, roundNo));
        return result;
    }

    @PutMapping("/staff/customers/{customerId}/read")
    @Transactional
    public Map<String, Object> markAsRead(@PathVariable Long customerId, @RequestParam Long upToId,
                                          @RequestParam Long round) {
        User actor = current.get();
        requireSupport(actor);
        ThreadState thread = state(customerId, true);
        requireOwner(thread, actor.getId());
        requireRound(thread, round);
        if (upToId < 1) {
            throw ErrorUtil.bad("Mã tin nhắn không hợp lệ");
        }
        int updated = messages.markCustomerMessagesRead(customerId, upToId, round);
        if (updated > 0) {
            events.changed(customerId);
        }
        return Map.of("updated", updated);
    }

    @PutMapping("/customer/read")
    @Transactional
    public Map<String, Object> markAsReadForCustomer(@RequestParam Long upToId) {
        User actor = current.get();
        requireCustomer(actor);
        if (upToId < 1) {
            throw ErrorUtil.bad("Mã tin nhắn không hợp lệ");
        }
        int updated = messages.markStaffMessagesRead(actor.getId(), upToId);
        if (updated > 0) events.changed(actor.getId());
        return Map.of("updated", updated);
    }
}
