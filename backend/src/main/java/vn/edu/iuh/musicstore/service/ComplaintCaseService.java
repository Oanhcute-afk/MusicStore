package vn.edu.iuh.musicstore.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.repository.*;
import vn.edu.iuh.musicstore.model.*;
import java.util.*;
import java.time.LocalDateTime;
import java.math.BigDecimal;

@Service
public class ComplaintCaseService {
    @org.springframework.beans.factory.annotation.Autowired
    private AuditLog audit;
    private final JdbcTemplate db;
    private final CurrentUser current;
    private final OrderRepository orders;
    private final OrderItemRepository lines;
    private final OrderService orderService;
    private final CustomerNotificationService notifications;
    public ComplaintCaseService(JdbcTemplate db, CurrentUser current, OrderRepository orders, OrderItemRepository lines,
        OrderService orderService, CustomerNotificationService notifications) {
        this.db = db;
        this.current = current;
        this.orders = orders;
        this.lines = lines;
        this.orderService = orderService;
        this.notifications = notifications;
    }

    private static final String CANCEL_STATE_SQL = "(SELECT e.status FROM order_case_events e WHERE e.case_id=c.id AND e.status IN ('CANCEL_REQUEST','CANCEL_APPROVED','CANCEL_REJECTED') ORDER BY e.id DESC LIMIT 1)";
    private static final String FIELDS = "c.id,c.order_id,c.order_item_id,c.serial_id,(SELECT s.serial_code FROM instrument_serials s WHERE s.id=c.serial_id) AS serial_code,c.requested_quantity,c.refund_amount,c.kind,c.status,c.reason,c.inspection,c.decision,c.decision_note,c.completion_note,c.created_at,c.updated_at,c.closed_at,(c.image_bytes IS NOT NULL) AS has_image,o.order_code,oi.product_name,oi.quantity AS purchased_quantity,oi.warranty_months," + CANCEL_STATE_SQL + " AS cancel_state";
    private static final String FROM = " FROM order_cases c JOIN orders o ON o.id=c.order_id LEFT JOIN order_items oi ON oi.id=c.order_item_id ";
    private static final String SUBMISSION_NOTICE = "Cảm ơn bạn đã gửi khiếu nại, chúng tôi sẽ xem xét, vui lòng không gửi nhiều lần";
    private volatile boolean blockTableChecked = false;

    private void ensureBlockTable() {
        if (blockTableChecked) return;
        try {
            db.execute("""
                CREATE TABLE IF NOT EXISTS order_item_complaint_blocks (
                  id BIGINT AUTO_INCREMENT PRIMARY KEY,
                  order_id BIGINT NOT NULL,
                  order_item_id BIGINT NOT NULL,
                  customer_id BIGINT NOT NULL,
                  blocked_by BIGINT NOT NULL,
                  reason VARCHAR(480) NOT NULL,
                  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
                  unblocked_at DATETIME(6) NULL,
                  unblocked_by BIGINT NULL,
                  INDEX idx_oicb_item(order_item_id, customer_id, unblocked_at),
                  INDEX idx_oicb_order(order_id, unblocked_at)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
            blockTableChecked = true;
        } catch (Exception ignored) {
            // In unit tests with mocked JdbcTemplate or read-only DB user, skip auto-DDL.
        }
    }

    private List<Map<String, Object>> activeBlock(Long customerId, Long itemId) {
        if (customerId == null || itemId == null) return List.of();
        ensureBlockTable();
        try {
            return db.queryForList(
                "SELECT b.id,b.order_item_id,b.reason,b.created_at,u.full_name AS blocked_by_name FROM order_item_complaint_blocks b LEFT JOIN users u ON u.id=b.blocked_by WHERE b.customer_id=? AND b.order_item_id=? AND b.unblocked_at IS NULL ORDER BY b.id DESC LIMIT 1",
                customerId, itemId);
        } catch (Exception e) {
            return List.of();
        }
    }

    public Object blockedItemsForOrder(Long orderId) {
        var u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        var o = orders.findByIdAndCustomerId(orderId, u.getId()).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
        ensureBlockTable();
        try {
            return db.queryForList(
                "SELECT order_item_id,reason,created_at FROM order_item_complaint_blocks WHERE order_id=? AND customer_id=? AND unblocked_at IS NULL ORDER BY id DESC",
                o.getId(), u.getId());
        } catch (Exception e) {
            return List.of();
        }
    }

    private User staff(boolean leader) {
        User u = current.get();
        if (!(leader ? Set.of("ADMIN", "STAFF_LEADER") : Set.of("ADMIN", "STAFF_LEADER", "STAFF")).contains(u.getRole()))
            throw ErrorUtil.forbidden();
        return u;
    }

    private String valid(String s) {
        if (s == null || s.trim().length() < 5 || s.trim().length() > 480)
            throw ErrorUtil.bad("Nội dung từ 5 đến 480 ký tự");
        return s.trim();
    }

    private Order lock(Long id) {
        return orders.lockById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
    }

    private Map<String, Object> row(Long id, boolean locked) {
        var result = db.queryForList("SELECT " + FIELDS + FROM + "WHERE c.id=?" + (locked ? " FOR UPDATE" : ""),
            id);
        if (result.isEmpty())
            throw ErrorUtil.notFound("Không thấy hồ sơ");
        return result.get(0);
    }

    private Map<String, Object> row(Long id) {
        return row(id, false);
    }

    private long number(Object n) {
        return ((Number) n).longValue();
    }

    private void event(Long id, User actor, String status, String note) {
        db.update("INSERT INTO order_case_events(case_id,actor_id,status,note) VALUES(?,?,?,?)", id, actor.getId(),
            status, note);
    }

    private void notify(Order o, String title, String text) {
        notifications.send(o.getCustomerId(), o.getId(), title, text);
    }

    private OrderItem item(Order order, Long itemId) {
        return lines.lockByOrderId(order.getId()).stream().filter(x -> itemId.equals(x.getId())).findFirst().orElseThrow(() -> ErrorUtil.bad("Sản phẩm không thuộc đơn"));
    }

    private void checkQty(OrderItem line, int qty) {
        if (qty < 1 || qty > line.getQuantity() - line.getRefundedQuantity())
            throw ErrorUtil.bad("Số lượng vượt số lượng chưa hoàn tiền");
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object create(Long orderId, String kind, String reason, Long itemId, int qty, List<byte[]> images) {
        return create(orderId, kind, reason, itemId, qty, images, null);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object create(Long orderId, String kind, String reason, Long itemId, int qty, List<byte[]> images,
        Long serialId) {
        User u = current.get();
        Order o = lock(orderId);
        if (!"CUSTOMER".equals(u.getRole()) || !u.getId().equals(o.getCustomerId()))
            throw ErrorUtil.forbidden();
        if (kind == null || !Set.of("COMPLAINT", "WARRANTY").contains(kind) || itemId == null)
            throw ErrorUtil.bad("Chọn loại yêu cầu và sản phẩm");
        reason = valid(reason);
        OrderItem line = item(o, itemId);
        checkQty(line, qty);
        var serials = db.queryForList("SELECT id FROM instrument_serials WHERE order_item_id=? AND retired_at IS NULL FOR UPDATE",
            Long.class, itemId);
        if (serialId != null && (!serials.contains(serialId) || qty != 1))
            throw ErrorUtil.bad("Serial không thuộc sản phẩm hoặc số lượng phải là 1");
        if (!serials.isEmpty() && serialId == null)
            throw ErrorUtil.bad("Chọn serial nhạc cụ cần xử lý");
        var blocks = activeBlock(u.getId(), itemId);
        if (!blocks.isEmpty())
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN,
                "Bạn đã bị quản trị viên tạm khóa quyền gửi khiếu nại cho sản phẩm này: " + blocks.get(0).get("reason"));
        if (!"DELIVERED".equals(o.getStatus()) || o.getCompletedAt() == null)
            throw ErrorUtil.bad("Đơn chưa giao thành công");
        if ("COMPLAINT".equals(kind)) {
            if (o.getFinalizedAt() != null || !LocalDateTime.now().isBefore(o.getCompletedAt().plusDays(7)))
                throw ErrorUtil.bad("Đã hết thời hạn khiếu nại");
            if (o.getComplaintAt() == null || o.getComplaintResolvedAt() != null)
                orderService.complain(orderId, reason);
        } else if (o.getFinalizedAt() == null || (line.getWarrantyMonths() > 0 && !LocalDateTime.now().isBefore(o.getCompletedAt()
            .plusMonths(line.getWarrantyMonths()))))
            throw ErrorUtil.bad("Sản phẩm chưa hoàn tất đơn hoặc đã hết hạn bảo hành");
        if (images == null || images.size() > 3)
            throw ErrorUtil.bad("Tối đa 3 ảnh minh chứng");
        db.update("INSERT INTO order_cases(order_id,order_item_id,requested_quantity,kind,status,reason,serial_id) VALUES(?,?,?,?,'SUBMITTED',?,?)",
            orderId, itemId, qty, kind, reason, serialId);
        Long id = db.queryForObject("SELECT MAX(id) FROM order_cases WHERE order_id=?", Long.class, orderId);
        for (byte[] photo : images)
            db.update("INSERT INTO order_case_images(case_id,image_bytes) VALUES(?,?)", id, photo);
        event(id, u, "SUBMITTED", reason);
        notify(o, "Đã tiếp nhận thông tin khiếu nại #" + id, SUBMISSION_NOTICE);
        notifications.staffNotice(orderId, "cases", id, "Hồ sơ mới", "Có yêu cầu khiếu nại / bảo hành mới", "STAFF", "STAFF_LEADER", "ADMIN");
        var response = new LinkedHashMap<String, Object>((Map<String, Object>) detail(id));
        response.put("submissionNotice", SUBMISSION_NOTICE);
        return response;
    }

    public Object mine(Long orderId) {
        var u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        var o = orders.findByIdAndCustomerId(orderId, u.getId()).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
        var list = db.queryForList("SELECT " + FIELDS + FROM + "WHERE c.order_id=? ORDER BY c.id DESC", o.getId());
        for (var row : list)
            row.remove("cancel_state");
        return list;
    }

    public Object page(String q, String status, int page, int size) {
        staff(false);
        size = Math.max(1, Math.min(100, size));
        String where = " WHERE 1=1";
        List<Object> params = new ArrayList<>();
        if ("OPEN".equals(status))
            where += " AND c.status<>'CLOSED'";
        else if ("CANCEL_REQUEST".equals(status))
            where += " AND c.status IN ('SUBMITTED','RECEIVED') AND " + CANCEL_STATE_SQL + "='CANCEL_REQUEST'";
        else if (!"ALL".equals(status) && !status.isBlank()) {
            where += " AND c.status=?";
            params.add(status);
        }
        if (!q.isBlank()) {
            where += " AND CONCAT_WS(' ',o.order_code,c.id,oi.product_name,c.reason) LIKE ? ESCAPE '!'";
            params.add("%" + q.trim().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
        }
        long total = db.queryForObject("SELECT COUNT(*)" + FROM + where, Long.class, params.toArray());
        long pages = (total + size - 1) / size;
        page = (int) Math.max(0, Math.min(page, Math.max(0, pages - 1)));
        params.add(size);
        params.add((long) page * size);
        return Map.of("items", db.queryForList("SELECT " + FIELDS + FROM + where + " ORDER BY (c.status='CLOSED'),c.id DESC LIMIT ? OFFSET ?",
            params.toArray()), "total", total, "pages", pages, "page", page, "size", size);
    }

    public Object all() {
        staff(false);
        return db.queryForList("SELECT " + FIELDS + FROM + "ORDER BY (c.status='CLOSED'),c.id DESC LIMIT 500");
    }

    private Map<String, Object> allowed(Long id) {
        var c = row(id);
        var u = current.get();
        Order o = orders.findById(number(c.get("order_id"))).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
        if (!Set.of("ADMIN", "STAFF_LEADER", "STAFF").contains(u.getRole()) && !("CUSTOMER".equals(u.getRole())
            && u.getId().equals(o.getCustomerId())))
            throw ErrorUtil.forbidden();
        return c;
    }

    public Object detail(Long id) {
        var c = new LinkedHashMap<String, Object>(allowed(id));
        boolean customer = "CUSTOMER".equals(current.get().getRole());
        if (customer)
            c.remove("cancel_state");
        String eventFilter = customer ? " AND e.status NOT IN ('CANCEL_REQUEST','CANCEL_APPROVED','CANCEL_REJECTED','LEADER_REQUEST','BLOCK_ITEM','UNBLOCK_ITEM')" : "";
        var out = new LinkedHashMap<String, Object>();
        out.put("case", c);
        out.put("events", db.queryForList("SELECT e.status,e.note,e.created_at,u.full_name AS actor_name,u.role AS actor_role FROM order_case_events e LEFT JOIN users u ON u.id=e.actor_id WHERE e.case_id=?" + eventFilter + " ORDER BY e.id",
            id));
        out.put("items", lines.findByOrderId(number(c.get("order_id"))));
        out.put("imageIds", db.queryForList("SELECT id FROM order_case_images WHERE case_id=? ORDER BY id",
            Long.class, id));
        if (!customer && c.get("order_item_id") != null) {
            Long orderId = number(c.get("order_id"));
            Long itemId = number(c.get("order_item_id"));
            Long count = db.queryForObject("SELECT COUNT(*) FROM order_cases WHERE order_id=? AND order_item_id=?",
                Long.class, orderId, itemId);
            out.put("itemCaseCount", count == null ? 1L : count);
            Order o = orders.findById(orderId).orElse(null);
            if (o != null) {
                var blocks = activeBlock(o.getCustomerId(), itemId);
                out.put("itemBlock", blocks.isEmpty() ? null : blocks.get(0));
            }
        }
        return out;
    }

    public byte[] image(Long id, Long imageId) {
        allowed(id);
        var found = imageId == null ? db.query("SELECT image_bytes FROM order_cases WHERE id=? AND image_bytes IS NOT NULL",
        (rs, n) -> rs.getBytes(1), id) : db.query("SELECT image_bytes FROM order_case_images WHERE case_id=? AND id=?",
        (rs, n) -> rs.getBytes(1), id, imageId);
        if (found.isEmpty())
            throw ErrorUtil.notFound("Không có ảnh");
        return found.get(0);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object message(Long id, String note) {
        note = valid(note);
        var first = allowed(id);
        Order o = lock(number(first.get("order_id")));
        var c = row(id, true);
        User actor = current.get();
        if ("CLOSED".equals(c.get("status")))
            throw ErrorUtil.bad("Hồ sơ đã đóng");
        event(id, actor, "MESSAGE", note);
        db.update("UPDATE order_cases SET updated_at=CURRENT_TIMESTAMP(6) WHERE id=?", id);
        if (!"CUSTOMER".equals(actor.getRole()))
            notify(o, "Có thông tin bổ sung về hồ sơ #" + id, note);
        return detail(id);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object act(Long id, String action, String note, String decision, Long itemId, Integer quantity,
        Integer verifiedWarrantyMonths, boolean sellable, boolean physicalDone) {
        if (action == null)
            throw ErrorUtil.bad("Thiếu thao tác");
        User actor = staff(!Set.of("ACCEPT", "INSPECT", "REQUEST_CANCEL", "LEADER_REQUEST").contains(action));
        if ("REQUEST_CANCEL".equals(action) && !"STAFF".equals(actor.getRole()))
            throw ErrorUtil.forbidden();
        note = valid(note);
        var first = row(id);
        Order o = lock(number(first.get("order_id")));
        var c = row(id, true);
        String status = String.valueOf(c.get("status")), kind = String.valueOf(c.get("kind"));
        String cancelState = c.get("cancel_state") == null ? null : String.valueOf(c.get("cancel_state"));
        boolean pendingCancel = "CANCEL_REQUEST".equals(cancelState);
        String next;
        String eventStatus = null;
        boolean sendStatusUpdate = true;
        Long stored = c.get("order_item_id") == null ? null : number(c.get("order_item_id"));
        int qty = c.get("requested_quantity") == null ? 0 : (int) number(c.get("requested_quantity"));
        switch (action) {
            case "ACCEPT" -> {
                if (!status.equals("SUBMITTED"))
                    throw ErrorUtil.bad("Hồ sơ không còn mới");
                if (pendingCancel)
                    throw ErrorUtil.bad("Hồ sơ đang chờ Leader xác nhận hủy tiếp nhận");
                next = "RECEIVED";
            }
            case "LEADER_REQUEST" -> {
                if (status.equals("CLOSED"))
                    throw ErrorUtil.bad("Hồ sơ đã đóng");
                next = status;
                eventStatus = "LEADER_REQUEST";
                sendStatusUpdate = false;
                notifications.staffNotice(o.getId(), "cases", id, "Nhân viên gửi yêu cầu lên Leader (#" + id + ")",
                    note, "STAFF_LEADER", "ADMIN");
            }
            case "REQUEST_CANCEL" -> {
                if (!status.equals("SUBMITTED"))
                    throw ErrorUtil.bad("Chỉ có thể gửi yêu cầu hủy tiếp nhận khi hồ sơ mới gửi");
                if (pendingCancel)
                    throw ErrorUtil.bad("Đã có yêu cầu xác nhận hủy đang chờ Leader xử lý");
                next = "SUBMITTED";
                eventStatus = "CANCEL_REQUEST";
                sendStatusUpdate = false;
                String type = "WARRANTY".equals(kind) ? "bảo hành" : "khiếu nại / đổi trả";
                notifications.staffNotice(o.getId(), "cases", id, "Đề nghị xác nhận hủy hồ sơ #" + id,
                    "Nhân viên yêu cầu hủy tiếp nhận " + type + ": " + note, "STAFF_LEADER", "ADMIN");
            }
            case "APPROVE_CANCEL" -> {
                if (!Set.of("SUBMITTED", "RECEIVED").contains(status) || !pendingCancel)
                    throw ErrorUtil.bad("Không có đề nghị hủy đang chờ xác nhận");
                var reqNotes = db.queryForList(
                    "SELECT note FROM order_case_events WHERE case_id=? AND status='CANCEL_REQUEST' ORDER BY id DESC LIMIT 1",
                    String.class, id);
                String staffReason = reqNotes.isEmpty() ? note : reqNotes.get(0);
                if (!kind.equals("WARRANTY")) {
                    boolean last = db.queryForList("SELECT id FROM order_cases WHERE order_id=? AND id<>? AND kind='COMPLAINT' AND status<>'CLOSED' FOR UPDATE",
                        Long.class, o.getId(), id).isEmpty();
                    orderService.finishItemCase(o.getId(), "REJECT", stored, qty, false, note, last);
                }
                db.update("UPDATE order_cases SET decision='REJECT',decision_note=?,completion_note=?,refund_amount=?,closed_at=CURRENT_TIMESTAMP(6) WHERE id=?",
                    staffReason, note, BigDecimal.ZERO, id);
                event(id, actor, "CANCEL_APPROVED", note);
                next = "CLOSED";
                sendStatusUpdate = false;
                notify(o, "Hồ sơ #" + id + " không được chấp nhận", note);
                notifications.staffNotice(o.getId(), "cases", id, "Leader đã xác nhận hủy hồ sơ #" + id, note, "STAFF");
            }
            case "REJECT_CANCEL" -> {
                if (!Set.of("SUBMITTED", "RECEIVED").contains(status) || !pendingCancel)
                    throw ErrorUtil.bad("Không có đề nghị hủy đang chờ xác nhận");
                next = status;
                eventStatus = "CANCEL_REJECTED";
                sendStatusUpdate = false;
                notifications.staffNotice(o.getId(), "cases", id, "Leader không đồng ý hủy hồ sơ #" + id, note, "STAFF");
            }
            case "INSPECT" -> {
                if (!status.equals("RECEIVED"))
                    throw ErrorUtil.bad("Cần tiếp nhận trước");
                if (pendingCancel)
                    throw ErrorUtil.bad("Cần xác nhận hoặc từ chối đề nghị hủy của nhân viên trước");
                next = "INSPECTED";
                db.update("UPDATE order_cases SET inspection=? WHERE id=?", note, id);
                notifications.staffNotice(o.getId(), "cases", id, "Hồ sơ #" + id + " đã kiểm tra sản phẩm",
                    "Nhân viên đã kiểm tra sản phẩm và gửi lên Staff Leader đưa ra phương án xử lý cuối cùng: " + note,
                    "STAFF_LEADER", "ADMIN");
            }
            case "DECIDE" -> {
                if (!status.equals("INSPECTED"))
                    throw ErrorUtil.bad("Cần kiểm tra trước");
                if (decision == null || !(kind.equals("WARRANTY") ? Set.of("REPAIR", "REJECT") : Set.of("EXCHANGE",
                    "REFUND", "REJECT")).contains(decision))
                    throw ErrorUtil.bad("Phương án không hợp lệ");
                // Legacy whole-order case: staff must explicitly select the affected line and quantity.
                if (stored == null && !"REJECT".equals(decision)) {
                    if (itemId == null)
                        throw ErrorUtil.bad("Chọn sản phẩm cần xử lý");
                    stored = itemId;
                    qty = quantity == null ? 1 : quantity;
                }
                if (stored != null) {
                    OrderItem line = item(o, stored);
                    if (qty == 0)
                        qty = quantity == null ? line.getQuantity() - line.getRefundedQuantity() : quantity;
                    if (!"REJECT".equals(decision))
                        checkQty(line, qty);
                    if (kind.equals("WARRANTY") && "REPAIR".equals(decision) && line.getWarrantyMonths() == 0) {
                        if (verifiedWarrantyMonths == null || verifiedWarrantyMonths < 1 || verifiedWarrantyMonths > 120
                            || o.getCompletedAt() == null || !LocalDateTime.now().isBefore(o.getCompletedAt().plusMonths(verifiedWarrantyMonths)))
                            throw ErrorUtil.bad("Cần xác minh thời hạn bảo hành còn hiệu lực của sản phẩm cũ (1–120 tháng)");
                        line.setWarrantyMonths(verifiedWarrantyMonths);
                        lines.save(line);
                        event(id, actor, "MESSAGE", "Đã xác minh bảo hành " + verifiedWarrantyMonths + " tháng kể từ ngày giao hàng theo chứng từ; "
                            + note);
                    }
                }
                db.update("UPDATE order_cases SET decision=?,decision_note=?,order_item_id=?,requested_quantity=? WHERE id=?",
                    decision, note, stored, qty == 0 ? null : qty, id);
                next = "DECIDED";
                notify(o, "Có kết quả xử lý hồ sơ #" + id, decision + ": " + note);
            }
            case "COMPLETE" -> {
                if (!status.equals("DECIDED"))
                    throw ErrorUtil.bad("Cần quyết định phương án trước");
                String chosen = String.valueOf(c.get("decision"));
                if (!"REJECT".equals(chosen) && !physicalDone)
                    throw ErrorUtil.bad("Xác nhận đã thực hiện phương án");
                BigDecimal refund = BigDecimal.ZERO;
                if (!kind.equals("WARRANTY")) {
                    if (!"REJECT".equals(chosen) && (stored == null || qty == 0))
                        throw ErrorUtil.bad("Hồ sơ cũ chưa có sản phẩm/số lượng; cần mở lại quyết định trước khi hoàn tất");
                    boolean last = db.queryForList("SELECT id FROM order_cases WHERE order_id=? AND id<>? AND kind='COMPLAINT' AND status<>'CLOSED' FOR UPDATE",
                        Long.class, o.getId(), id).isEmpty();
                    refund = orderService.finishItemCase(o.getId(), chosen, stored, qty, sellable, note, last);
                    if (c.get("serial_id") != null && Set.of("REFUND", "EXCHANGE").contains(chosen))
                        db.update("UPDATE instrument_serials SET retired_at=NOW(6) WHERE id=?", c.get("serial_id"));
                }
                db.update("UPDATE order_cases SET completion_note=?,refund_amount=?,closed_at=CURRENT_TIMESTAMP(6) WHERE id=?",
                    note, refund, id);
                next = "CLOSED";
                notify(o, "Hồ sơ #" + id + " đã hoàn tất", note + (refund.signum() > 0 ? ". Hoàn tiền mô phỏng: "
                    + refund.toPlainString() + " đ" : ""));
            }
            case "REOPEN_DECISION" -> {
                if (!status.equals("DECIDED") || stored != null && qty > 0)
                    throw ErrorUtil.bad("Chỉ dùng cho hồ sơ cũ thiếu thông tin");
                next = "INSPECTED";
                db.update("UPDATE order_cases SET decision=NULL,decision_note=NULL WHERE id=?", id);
            }
            default -> throw ErrorUtil.bad("Thao tác không hợp lệ");
        }
        db.update("UPDATE order_cases SET status=?,updated_at=CURRENT_TIMESTAMP(6) WHERE id=?", next, id);
        event(id, actor, eventStatus != null ? eventStatus : next, note);
        if (sendStatusUpdate) {
            OrderUpdateMessage update = OrderUpdateMessage.forCase(next, id, kind, o.getOrderCode());
            if (update != null)
                notify(o, update.title(), update.message());
        }
        var auditBefore = new LinkedHashMap<String, Object>();
        auditBefore.put("status", status);
        if (cancelState != null)
            auditBefore.put("cancelState", cancelState);
        if (c.get("decision") != null)
            auditBefore.put("decision", c.get("decision"));
        var auditAfter = new LinkedHashMap<String, Object>();
        auditAfter.put("status", next);
        auditAfter.put("reason", note);
        if ("REQUEST_CANCEL".equals(action))
            auditAfter.put("cancelState", "CANCEL_REQUEST");
        else if ("APPROVE_CANCEL".equals(action)) {
            auditAfter.put("cancelState", "CANCEL_APPROVED");
            auditAfter.put("decision", "REJECT");
        } else if ("REJECT_CANCEL".equals(action))
            auditAfter.put("cancelState", "CANCEL_REJECTED");
        else if ("DECIDE".equals(action))
            auditAfter.put("decision", decision);
        else if ("REOPEN_DECISION".equals(action))
            auditAfter.put("decision", "");
        else if (c.get("decision") != null)
            auditAfter.put("decision", c.get("decision"));
        if ("COMPLETE".equals(action)) {
            var closed = row(id);
            if (closed.get("refund_amount") != null)
                auditAfter.put("refundAmount", closed.get("refund_amount"));
        }
        audit.record(action, "order_cases", id, auditBefore, auditAfter);
        return detail(id);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object blockCustomerForItem(Long caseId, String reason) {
        User admin = current.get();
        if (!"ADMIN".equals(admin.getRole()))
            throw ErrorUtil.forbidden();
        reason = valid(reason);
        var first = row(caseId);
        Order o = lock(number(first.get("order_id")));
        var c = row(caseId, true);
        if (c.get("order_item_id") == null)
            throw ErrorUtil.bad("Hồ sơ cũ chưa gắn sản phẩm cụ thể");
        Long itemId = number(c.get("order_item_id"));
        ensureBlockTable();
        if (!activeBlock(o.getCustomerId(), itemId).isEmpty())
            throw ErrorUtil.bad("Khách hàng đã bị cấm khiếu nại sản phẩm này rồi");
        db.update(
            "INSERT INTO order_item_complaint_blocks(order_id,order_item_id,customer_id,blocked_by,reason) VALUES(?,?,?,?,?)",
            o.getId(), itemId, o.getCustomerId(), admin.getId(), reason);
        event(caseId, admin, "BLOCK_ITEM", "Admin cấm khách khiếu nại sản phẩm này: " + reason);
        notify(o, "Tạm khóa quyền gửi khiếu nại sản phẩm",
            "Quản trị viên đã khóa quyền gửi thêm khiếu nại cho sản phẩm trong đơn " + o.getOrderCode() + ". Lý do: " + reason);
        audit.record("BLOCK_COMPLAINT", "order_cases", caseId,
            Map.of("blocked", false), Map.of("blocked", true, "orderItemId", itemId, "reason", reason));
        return detail(caseId);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public Object unblockCustomerForItem(Long caseId, String reason) {
        User admin = current.get();
        if (!"ADMIN".equals(admin.getRole()))
            throw ErrorUtil.forbidden();
        reason = valid(reason);
        var first = row(caseId);
        Order o = lock(number(first.get("order_id")));
        var c = row(caseId, true);
        if (c.get("order_item_id") == null)
            throw ErrorUtil.bad("Hồ sơ cũ chưa gắn sản phẩm cụ thể");
        Long itemId = number(c.get("order_item_id"));
        ensureBlockTable();
        int updated = db.update(
            "UPDATE order_item_complaint_blocks SET unblocked_at=CURRENT_TIMESTAMP(6),unblocked_by=? WHERE customer_id=? AND order_item_id=? AND unblocked_at IS NULL",
            admin.getId(), o.getCustomerId(), itemId);
        if (updated == 0)
            throw ErrorUtil.bad("Sản phẩm này hiện không bị cấm khiếu nại");
        event(caseId, admin, "UNBLOCK_ITEM", "Admin gỡ cấm khiếu nại sản phẩm này: " + reason);
        notify(o, "Đã mở lại quyền gửi khiếu nại sản phẩm",
            "Quản trị viên đã mở lại quyền gửi khiếu nại cho sản phẩm trong đơn " + o.getOrderCode() + ".");
        audit.record("UNBLOCK_COMPLAINT", "order_cases", caseId,
            Map.of("blocked", true), Map.of("blocked", false, "orderItemId", itemId, "reason", reason));
        return detail(caseId);
    }
}
