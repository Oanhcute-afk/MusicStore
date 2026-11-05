package vn.edu.iuh.musicstore.controller;

import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.OrderService;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/staff/orders")
public class StaffOrderController {
    private final OrderService orders;
    private final org.springframework.jdbc.core.JdbcTemplate db;
    public StaffOrderController(OrderService orders, org.springframework.jdbc.core.JdbcTemplate db) {
        this.orders = orders;
        this.db = db;
    }

    @GetMapping
    public Object all() {
        return orders.all();
    }

    public record Assignment(Long staffId, Long expectedStaffId, String reason) {}

    @GetMapping("/processing-staff")
    public Object processingStaff() { return orders.processingStaffOptions(); }

    @GetMapping("/{id}/assignments")
    public Object assignments(@PathVariable Long id) { return orders.assignmentHistory(id); }

    @PutMapping("/{id}/assignment")
    public Object assign(@PathVariable Long id, @RequestBody Assignment request) {
        return orders.assign(id, request.staffId(), request.reason(), request.expectedStaffId());
    }

    @GetMapping("/attention")
    public Object attention() {
        // Fix logic: chỉ lấy đơn PENDING khi là COD hoặc đã thanh toán (PAID), tránh báo nhầm đơn thanh toán online chưa trả tiền
        return db.queryForList("SELECT o.id FROM orders o WHERE o.status IN ('PENDING','CANCEL_REQUESTED','INFO_INVALID') AND (o.payment_method='COD' OR o.status<>'PENDING' OR EXISTS(SELECT 1 FROM payments p WHERE p.order_id=o.id AND p.status='PAID'))",
            Long.class);
    }

    @GetMapping("/{id}")
    public Object one(@PathVariable Long id) {
        return orders.adminDetail(id);
    }

    public record RecipientEdit(String recipientName, String recipientPhone, String shippingAddress) {}

    @PutMapping("/{id}/recipient")
    public Object recipient(@PathVariable Long id, @RequestBody RecipientEdit data) {
        return orders.updateRecipient(id, data.recipientName(), data.recipientPhone(), data.shippingAddress());
    }

    @PostMapping("/{id}/resolve-complaint")
    public Object resolve(@PathVariable Long id, @RequestBody Map<String, String> body) {
        throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Sử dụng mục Khiếu nại & bảo hành để xử lý theo quy trình mới");
    }

    public record CancellationRequest(String reason) {}

    public record CancellationDecision(Boolean approve, String note, String requestedAt) {}

    @PostMapping("/{id}/cancel-request")
    public Object requestCancellation(@PathVariable Long id, @RequestBody CancellationRequest request) {
        return orders.requestStaffCancellation(id, request.reason());
    }

    @PostMapping("/{id}/cancel-decision")
    public Object decideCancellation(@PathVariable Long id, @RequestBody CancellationDecision request) {
        // Fix logic: bắt buộc kiểm tra approve != null trước khi gọi service để tránh NullPointerException khi unbox Boolean
        if (request.approve() == null) {
            throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Vui lòng chọn đồng ý hoặc từ chối");
        }
        return orders.decideCancellation(id, request.approve(), request.note(), request.requestedAt());
    }

    @PutMapping("/{id}/status")
    public Object status(@PathVariable Long id, @RequestBody Map<String, String> req) {
        String next = req.get("status");
        // Fix logic: chặn đổi trực tiếp các trạng thái giao hàng tại tab Đơn hàng để bắt buộc đồng bộ với bảng shipments ở tab Giao hàng
        if (next != null && Set.of("SHIPPING", "DELIVERED", "DELIVERY_FAILED", "WAITING_REDELIVERY").contains(next))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Vui lòng cập nhật trạng thái giao hàng tại tab Giao hàng để đồng bộ đơn vận chuyển và đơn hàng");
        return orders.transition(id, next, req.getOrDefault("note", ""));
    }
}
