package vn.edu.iuh.musicstore.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.repository.*;
import java.time.*;
import java.util.*;

@Service
public class ShipmentService {
    @org.springframework.beans.factory.annotation.Autowired
    private AuditLog auditTrail;

    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.jdbc.core.JdbcTemplate db;
    private final ShipmentRepository ships;
    private int failures(Long orderId) {
        return db.queryForObject("SELECT COUNT(*) FROM order_status_history WHERE order_id=? AND new_status='DELIVERY_FAILED'",
            Integer.class, orderId);
    }

    private void attempt(Shipment s, Long actor) {
        db.update("INSERT INTO shipment_attempts(shipment_id,order_id,tracking_code,assigned_staff_id,actor_id,status) VALUES(?,?,?,?,?,'SHIPPING')",
            s.getId(), s.getOrderId(), s.getTrackingCode(), s.getAssignedStaffId(), actor);
    }

    @Transactional
    public Object schedule(Long id, LocalDateTime at, String reason, boolean cancel, boolean returned) {
        User actor = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(actor.getRole()))
            throw ErrorUtil.forbidden();
        lockShipmentOrder(id);
        Shipment s = ships.lockShipmentById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy vận chuyển"));
        var auditBefore = auditTrail == null ? Map. < String, Object > of() : new LinkedHashMap<>(auditTrail.snapshot(s));
        if (auditTrail != null)
            auditBefore.putAll(db.queryForMap("SELECT retry_at,retry_approved FROM shipments WHERE id=?", id));
        if (!"WAITING_REDELIVERY".equals(s.getStatus()))
            throw ErrorUtil.bad("Chỉ xử lý chuyến chờ giao lại");
        if (reason == null || reason.trim().length() < 5 || reason.length() > 400)
            throw ErrorUtil.bad("Nhập lý do 5–400 ký tự");
        Order o = orders.findById(s.getOrderId()).orElseThrow();
        if (cancel) {
            if (!returned)
                throw ErrorUtil.bad("Phải xác nhận hàng đã quay về kho và còn bán được");
            s.setStatus("CANCELLED");
            s.setFailureReason(reason);
            ships.saveAndFlush(s);
            db.update("UPDATE shipments SET retry_at=NULL,retry_approved=0 WHERE id=?", id);
            orderService.cancelFailedShipment(o.getId(), "Hủy do giao thất bại: " + reason);
        } else {
            if (at == null || !at.isAfter(LocalDateTime.now()))
                throw ErrorUtil.bad("Lịch giao lại phải ở tương lai");
            db.update("UPDATE shipments SET retry_at=?,retry_approved=1 WHERE id=?", at, id);
            orderService.logShipment(o, actor.getId(), "Hẹn giao lại: " + at + "; " + reason);
            notifications.send(o.getCustomerId(), o.getId(), "Lịch giao lại", "Đơn " + o.getOrderCode() + " dự kiến giao lại "
                + at);
        }
        if (auditTrail != null) {
            var after = new LinkedHashMap<>(auditTrail.snapshot(s));
            after.putAll(db.queryForMap("SELECT retry_at,retry_approved FROM shipments WHERE id=?", id));
            after.put("reason", reason);
            auditTrail.record(cancel ? "SHIP_CANCEL" : "SHIP_RETRY", "shipments", s.getId(), auditBefore, after);
        }
        return s;
    }

    private final OrderRepository orders;
    private final UserRepository users;
    private final CurrentUser current;
    private final OrderService orderService;
    private final CustomerNotificationService notifications;
    public ShipmentService(ShipmentRepository ships, OrderRepository orders, UserRepository users, CurrentUser current,
        OrderService orderService, CustomerNotificationService notifications) {
        this.ships = ships;
        this.orders = orders;
        this.users = users;
        this.current = current;
        this.orderService = orderService;
        this.notifications = notifications;
    }

    public record Create(Long orderId, Long assignedStaffId) {}

    @Transactional
    public Shipment create(Create req) {
        User u = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(u.getRole()))
            throw ErrorUtil.forbidden();
        Order o = orders.lockById(req.orderId()).orElseThrow(() -> ErrorUtil.notFound("Đơn không tồn tại"));
        if (!"READY_TO_SHIP".equals(o.getStatus()))
            throw ErrorUtil.bad("Đơn chưa sẵn sàng giao");
        Shipment previous = ships.lockByOrderId(o.getId()).orElse(null);
        if (previous != null && !"CANCELLED".equals(previous.getStatus()))
            throw ErrorUtil.bad("Đơn vận chuyển đã tồn tại");
        if (req.assignedStaffId() != null) {
            User assigned = users.findById(req.assignedStaffId()).orElseThrow(() -> ErrorUtil.bad("Nhân viên không tồn tại"));
            if (!Boolean.TRUE.equals(assigned.getIsActive()) || !Set.of("STAFF", "STAFF_LEADER", "ADMIN").contains(assigned.getRole()))
                throw ErrorUtil.bad("Người nhận phân công không phải nhân viên");
        }
        if (previous != null)
            orderService.logShipment(o, u.getId(), "Tạo lại sau chuyến đã hủy " + previous.getTrackingCode()
                + ": " + Objects.toString(previous.getFailureReason(), "").substring(0, Math.min(380, Objects.toString(previous.getFailureReason(),
                "").length())));
        var prior = auditTrail == null ? Map. < String, Object > of() : auditTrail.snapshot(previous);
        Shipment s = previous == null ? new Shipment() : previous;
        s.setFailureReason(null);
        s.setShippedAt(null);
        s.setDeliveredAt(null);
        s.setOrderId(o.getId());
        s.setCreatedBy(u.getId());
        s.setAssignedStaffId(req.assignedStaffId());
        s.setStatus("WAITING");
        s.setTrackingCode("SHIP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());
        s.setCreatedAt(LocalDateTime.now());
        Shipment saved = ships.saveAndFlush(s);
        db.update("UPDATE shipments SET delay_reason=NULL,delay_notified=0 WHERE id=?", saved.getId());
        orderService.logShipment(o, u.getId(), "Tạo chuyến giao: " + s.getTrackingCode());
        if (auditTrail != null)
            auditTrail.record("SHIP_CREATE", "shipments", saved.getId(), prior, auditTrail.snapshot(saved));
        notifications.employeeNotice(req.assignedStaffId(), o.getId(), "shipments", saved.getId(), "Chuyến giao được phân công", o.getOrderCode() + " cần giao hàng");
        return saved;
    }

    @Transactional
    public Object status(Long id, String next, String reason) {
        User u = current.get();
        lockShipmentOrder(id);
        Shipment s = ships.lockShipmentById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy đơn giao"));
        var auditBefore = auditTrail == null ? Map. < String, Object > of() : auditTrail.snapshot(s);
        if (!"ADMIN".equals(u.getRole()) && !"STAFF_LEADER".equals(u.getRole()) && !u.getId().equals(s.getAssignedStaffId()))
            throw ErrorUtil.forbidden();
        String now = s.getStatus();
        Map<String, Set<String>> flow = Map.of("WAITING", Set.of("SHIPPING"), "SHIPPING", Set.of("DELIVERED",
            "FAILED"), "FAILED",
            Set.of("WAITING_REDELIVERY"), "WAITING_REDELIVERY", Set.of("SHIPPING"), "DELIVERED", Set.of());
        if (!flow.getOrDefault(now, Set.of()).contains(next))
            throw ErrorUtil.bad("Trạng thái giao hàng không hợp lệ");
        if ("FAILED".equals(next) && (reason == null || reason.isBlank() || reason.length() > 400))
            throw ErrorUtil.bad("Phải nhập lý do giao thất bại (tối đa 400 ký tự)");
        if ("SHIPPING".equals(next) && "WAITING_REDELIVERY".equals(now)) {
            var plan = db.queryForMap("SELECT retry_at,retry_approved FROM shipments WHERE id=?", id);
            if (plan.get("retry_at") == null || !(Boolean.TRUE.equals(plan.get("retry_approved")) || plan.get("retry_approved") instanceof Number n
                && n.intValue() == 1))
                throw ErrorUtil.bad(failures(s.getOrderId()) >= 3 ? "Đã thất bại ít nhất 3 lần: Leader phải quyết định giao tiếp hoặc hủy" : "Cần Leader lên lịch giao lại");
            db.update("UPDATE shipments SET retry_at=NULL,retry_approved=0 WHERE id=?", id);
        }
        if ("SHIPPING".equals(next))
            attempt(s, u.getId());
        if (Set.of("FAILED", "DELIVERED").contains(next)) {
            int updated = db.update("UPDATE shipment_attempts SET status=?,finished_at=NOW(6),reason=? WHERE shipment_id=? AND status='SHIPPING'",
                next, reason, id);
            if (updated == 0)
                db.update("INSERT INTO shipment_attempts(shipment_id,order_id,tracking_code,assigned_staff_id,actor_id,status,started_at,finished_at,reason) VALUES(?,?,?,?,?,?,COALESCE(?,NOW(6)),NOW(6),?)",
                    id, s.getOrderId(), s.getTrackingCode(), s.getAssignedStaffId(), u.getId(), next, s.getShippedAt(),
                    reason);
        }
        String orderStatus = switch (next) {
            case "SHIPPING" -> "SHIPPING";
            case "DELIVERED" -> "DELIVERED";
            case "FAILED" -> "DELIVERY_FAILED";
            default -> "WAITING_REDELIVERY";
        };
        orderService.transition(s.getOrderId(), orderStatus, reason == null ? "Cập nhật giao hàng" : reason);
        if ("FAILED".equals(next)) {
            // Preserve DELIVERY_FAILED in order history, then automatically move to redelivery queue.
            orderService.transition(s.getOrderId(), "WAITING_REDELIVERY", "Tự động đưa vào hàng chờ giao lại: "
                + reason);
            s.setStatus("WAITING_REDELIVERY");
            Order o = orders.findById(s.getOrderId()).orElseThrow();
            notifications.send(o.getCustomerId(), o.getId(), "Giao hàng thất bại – chờ giao lại",
                "Đơn " + o.getOrderCode() + " giao thất bại. Lý do: " + reason
                + ". Nhân viên MusicStore sẽ sắp xếp giao lại.");
        } else
            s.setStatus(next);
        if ("SHIPPING".equals(next))
            s.setShippedAt(LocalDateTime.now());
        if ("DELIVERED".equals(next))
            s.setDeliveredAt(LocalDateTime.now());
        if ("FAILED".equals(next))
            s.setFailureReason(reason);
        ships.save(s);
        if (auditTrail != null)
            auditTrail.record("SHIP_STATUS", "shipments", s.getId(), auditBefore, auditTrail.snapshot(s));
        return s;
    }

    @Transactional
    public Object cancelWaiting(Long id, String reason) {
        User user = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(user.getRole()))
            throw ErrorUtil.forbidden();
        lockShipmentOrder(id);
        Shipment s = ships.lockShipmentById(id).orElseThrow(() -> ErrorUtil.notFound("Không tìm thấy vận chuyển"));
        var auditBefore = auditTrail == null ? Map. < String, Object > of() : auditTrail.snapshot(s);
        if (!"WAITING".equals(s.getStatus()))
            throw ErrorUtil.bad("Chỉ có thể hủy chuyến chưa bắt đầu giao");
        if (reason == null || reason.trim().length() < 5 || reason.trim().length() > 400)
            throw ErrorUtil.bad("Cần nhập lý do hủy chuyến");
        db.update("INSERT INTO shipment_attempts(shipment_id,order_id,tracking_code,assigned_staff_id,actor_id,status,finished_at,reason) VALUES(?,?,?,?,?,'CANCELLED',NOW(6),?)",
            s.getId(), s.getOrderId(), s.getTrackingCode(), s.getAssignedStaffId(), user.getId(), reason.trim());
        s.setStatus("CANCELLED");
        s.setFailureReason(reason.trim());
        ships.save(s);
        Order o = orders.findById(s.getOrderId()).orElseThrow();
        orderService.logShipment(o, user.getId(), "Hủy chuyến " + s.getTrackingCode() + ": " + reason.trim());
        notifications.send(o.getCustomerId(), o.getId(), "Đã hủy chuyến giao hàng",
            "Chuyến giao của đơn " + o.getOrderCode() + " đã hủy. Lý do: " + reason.trim());
        if (auditTrail != null)
            auditTrail.record("SHIP_CANCEL", "shipments", s.getId(), auditBefore, auditTrail.snapshot(s));
        return s;
    }

    private void lockShipmentOrder(Long id) {
        Long orderId = ships.orderIdForShipment(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy vận chuyển"));
        orders.lockById(orderId).orElseThrow(() -> ErrorUtil.notFound("Không thấy đơn"));
    }

    @Transactional
    public Object delay(Long id, String reason) {
        User actor = current.get();
        lockShipmentOrder(id);
        Shipment s = ships.lockShipmentById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy vận chuyển"));
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(actor.getRole()) && !Objects.equals(actor.getId(), s.getAssignedStaffId()))
            throw ErrorUtil.forbidden();
        if (!Set.of("WAITING", "SHIPPING", "WAITING_REDELIVERY").contains(s.getStatus())) throw ErrorUtil.bad("Chuyến giao đã kết thúc");
        if (reason == null || reason.isBlank() || reason.length() > 400) throw ErrorUtil.bad("Nhập lý do chậm giao tối đa 400 ký tự");
        Order o = orders.findById(s.getOrderId()).orElseThrow();
        int changed = db.update("UPDATE shipments SET delay_reason=? WHERE id=? AND NOT (delay_reason <=> ?)", reason.trim(), id, reason.trim());
        if (changed == 0) return detail(id);
        orderService.logShipment(o, actor.getId(), "Chậm giao: " + reason.trim());
        notifications.send(o.getCustomerId(), o.getId(), "Giao hàng chậm", reason.trim());
        return detail(id);
    }

    public Object detail(Long id) {
        User u = current.get();
        Shipment shipment = ships.findById(id).orElseThrow(() -> ErrorUtil.notFound("Không thấy vận chuyển"));
        if (!"ADMIN".equals(u.getRole()) && !"STAFF_LEADER".equals(u.getRole())
            && !u.getId().equals(shipment.getAssignedStaffId()))
            throw ErrorUtil.forbidden();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("shipment", shipment);
        result.put("attempts", db.queryForList("SELECT id,tracking_code,status,started_at,finished_at,reason FROM shipment_attempts WHERE shipment_id=? ORDER BY id DESC",
            id));
        result.put("failures", failures(shipment.getOrderId()));
        result.put("retry", db.queryForMap("SELECT retry_at,retry_approved,delay_reason FROM shipments WHERE id=?", id));
        result.put("orderDetail", orderService.adminDetail(shipment.getOrderId()));
        return result;
    }

    public Object all() {
        User u = current.get();
        // Re-created shipments reuse an ID but receive a new createdAt, so ID alone is not enough.
        Comparator<Shipment> newestFirst = Comparator
            .comparing(Shipment::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(Shipment::getId, Comparator.nullsLast(Comparator.reverseOrder()));
        return ships.findAll().stream()
            .filter(s -> !"STAFF".equals(u.getRole()) || u.getId().equals(s.getAssignedStaffId()))
            .sorted(newestFirst)
            .toList();
    }

    public Object staffOptions() {
        User u = current.get();
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(u.getRole()))
            throw ErrorUtil.forbidden();
        return users.findAll().stream().filter(x -> Boolean.TRUE.equals(x.getIsActive()) && Set.of("STAFF",
            "STAFF_LEADER").contains(x.getRole())).map(x -> Map.of("id",
            x.getId(), "fullName", x.getFullName(), "role", x.getRole())).toList();
    }
}
