package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.*;
import vn.edu.iuh.musicstore.service.*;
import java.util.*;
import java.io.*;

@RestController
@RequestMapping("/api")
public class OperationsController {
    private final JdbcTemplate db;
    private final CurrentUser current;
    private final AuditLog audit;
    public OperationsController(JdbcTemplate db, CurrentUser current, AuditLog audit) {
        this.db = db;
        this.current = current;
        this.audit = audit;
    }

    private void leader() {
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(current.get().getRole()))
            throw ErrorUtil.forbidden();
    }

    private Map<String, Object> one(String sql, Object... args) {
        var r = db.queryForList(sql, args);
        if (r.isEmpty())
            throw ErrorUtil.notFound("Không tìm thấy dữ liệu");
        return r.get(0);
    }

    @GetMapping("/leader/audit")
    public Object logs(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String action,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "") String from, @RequestParam(defaultValue = "") String to) {
        leader();
        try {
            if (!from.isBlank())
                java.time.LocalDate.parse(from);
            if (!to.isBlank())
                java.time.LocalDate.parse(to);
            if (!from.isBlank() && !to.isBlank() && from.compareTo(to) > 0)
                throw ErrorUtil.bad("Khoảng ngày không hợp lệ");
        } catch (java.time.format.DateTimeParseException ex) {
            throw ErrorUtil.bad("Ngày không hợp lệ");
        }
        return db.queryForList("""
     SELECT a.*, (SELECT e.note FROM order_case_events e
       WHERE a.target='order_cases' AND e.case_id=a.target_id AND e.actor_id=a.actor_id
         AND e.status=CASE a.action WHEN 'ACCEPT' THEN 'RECEIVED' WHEN 'INSPECT' THEN 'INSPECTED'
           WHEN 'DECIDE' THEN 'DECIDED' WHEN 'COMPLETE' THEN 'CLOSED' WHEN 'REOPEN_DECISION' THEN 'INSPECTED' END
         AND e.created_at<=a.created_at ORDER BY e.created_at DESC,e.id DESC LIMIT 1) AS event_note,
       CASE WHEN a.target='order_cases' THEN (SELECT o.order_code FROM order_cases c JOIN orders o ON o.id=c.order_id WHERE c.id=a.target_id) END AS order_code
     FROM audit_logs a WHERE (a.actor_name LIKE ? OR a.target LIKE ? OR CAST(a.target_id AS CHAR) LIKE ? OR a.before_json LIKE ? OR a.after_json LIKE ? OR CONCAT_WS(' ',CASE a.action WHEN 'EDITORIAL_SAVE' THEN 'Lưu nội dung nhạc cụ' WHEN 'LINK_BRAND' THEN 'Gán thương hiệu' WHEN 'UNLINK_BRAND' THEN 'Bỏ gán thương hiệu' WHEN 'ATTRIBUTE_SAVE' THEN 'Lưu giá trị thuộc tính' WHEN 'ATTRIBUTE_REMOVE' THEN 'Xóa giá trị thuộc tính' WHEN 'REVIEW_REPLY' THEN 'Phản hồi đánh giá' WHEN 'ORDER_STATUS' THEN 'Cập nhật trạng thái đơn hàng' WHEN 'ORDER_RECIPIENT' THEN 'Cập nhật thông tin nhận hàng' WHEN 'STOCK_COMPLETE' THEN 'Hoàn tất phiếu nhập kho' WHEN 'SHIP_CREATE' THEN 'Tạo chuyến giao phân công nhân viên' WHEN 'SHIP_RETRY' THEN 'Hẹn hoặc hủy giao lại' WHEN 'SHIP_STATUS' THEN 'Cập nhật giao hàng' WHEN 'SHIP_CANCEL' THEN 'Hủy chuyến giao' WHEN 'AI_SYNC' THEN 'Đồng bộ Redis' WHEN 'AI_REINDEX' THEN 'Reindex toàn bộ' WHEN 'DECIDE' THEN 'Đưa ra quyết định' WHEN 'REQUEST_CANCEL' THEN 'Đề nghị xác nhận hủy hồ sơ' WHEN 'APPROVE_CANCEL' THEN 'Xác nhận hủy hồ sơ' WHEN 'REJECT_CANCEL' THEN 'Từ chối đề nghị hủy hồ sơ' WHEN 'LEADER_REQUEST' THEN 'Gửi yêu cầu lên Leader' WHEN 'BLOCK_COMPLAINT' THEN 'Cấm khách khiếu nại sản phẩm' WHEN 'UNBLOCK_COMPLAINT' THEN 'Gỡ cấm khiếu nại sản phẩm' WHEN 'ADJUST' THEN 'Điều chỉnh tồn kho' WHEN 'VISIBILITY' THEN 'Hiện ẩn đánh giá' WHEN 'UPDATE' THEN IF(a.target IN ('products','variants'),'Cập nhật giá sản phẩm',IF(a.target='users','Khóa tài khoản','Cập nhật thông tin')) ELSE '' END,CASE WHEN a.after_json LIKE '%REFUND%' THEN 'Hoàn tiền' WHEN a.after_json LIKE '%EXCHANGE%' THEN 'Đổi hàng' WHEN a.after_json LIKE '%REJECT%' THEN 'Từ chối' ELSE '' END) LIKE ?)
       AND (?='' OR a.action=?) AND (?='' OR DATE(a.created_at)>=?) AND (?='' OR DATE(a.created_at)<=?) ORDER BY a.id DESC LIMIT 30 OFFSET ?
     """,
            "%" + q + "%", "%" + q + "%", "%" + q + "%", "%" + q + "%", "%" + q + "%", "%" + q + "%", action,
            action, from, from, to, to, Math.max(0, Math.min(100000, page)) * 30);
    }

    @GetMapping("/leader/reorder")
    public Object reorder(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page) {
        leader();
        return db.queryForList("""
 SELECT v.id,v.sku,p.name,v.stock_quantity AS available,v.reorder_min,COALESCE(s.sold,0) AS sold30,
 GREATEST(0,GREATEST(v.reorder_min,CEIL(COALESCE(s.sold,0)/30.0*14))-v.stock_quantity) AS suggested
 FROM product_variants v JOIN products p ON p.id=v.product_id JOIN categories c ON c.id=p.category_id LEFT JOIN brands b ON b.id=p.brand_id
 LEFT JOIN (SELECT i.variant_id,SUM(i.quantity-i.refunded_quantity) sold FROM order_items i JOIN orders o ON o.id=i.order_id WHERE o.status='DELIVERED' AND o.completed_at>=NOW()-INTERVAL 30 DAY GROUP BY i.variant_id) s ON s.variant_id=v.id
 WHERE v.is_active=1 AND p.is_active=1 AND c.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) AND CONCAT(p.name,' ',v.sku) LIKE ? ORDER BY suggested DESC,v.id LIMIT 30 OFFSET ?
 """,
            "%" + q + "%", Math.max(0, Math.min(100000, page)) * 30);
    }

    public record MinStock(Integer minimum) {}

    @PutMapping("/admin/reorder/{id}")
    @Transactional
    public void minimum(@PathVariable Long id, @RequestBody MinStock r) {
        if (r.minimum() == null || r.minimum() < 0 || r.minimum() > 100000)
            throw ErrorUtil.bad("Ngưỡng từ 0–100000");
        var old = one("SELECT reorder_min FROM product_variants WHERE id=? FOR UPDATE", id);
        db.update("UPDATE product_variants SET reorder_min=? WHERE id=?", r.minimum(), id);
        audit.record("UPDATE", "reorder", id, old, Map.of("reorder_min", r.minimum()));
    }

    @GetMapping("/warranties")
    public Object warranties() {
        var u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        return db.queryForList("""
 SELECT i.id AS item_id,o.id AS order_id,o.order_code,i.product_name,i.sku,i.quantity-i.refunded_quantity AS quantity,i.warranty_months,o.completed_at AS start_at,
 CASE WHEN i.warranty_months>0 THEN DATE_ADD(o.completed_at,INTERVAL i.warranty_months MONTH) END AS end_at,
 (SELECT GROUP_CONCAT(s.serial_code ORDER BY s.id SEPARATOR ', ') FROM instrument_serials s WHERE s.order_item_id=i.id AND s.retired_at IS NULL) AS serials,
 (SELECT COUNT(*) FROM order_cases c WHERE c.order_item_id=i.id AND c.kind='WARRANTY' AND c.status='CLOSED') AS repairs
 FROM order_items i JOIN orders o ON o.id=i.order_id WHERE o.customer_id=? AND o.status='DELIVERED' AND o.finalized_at IS NOT NULL AND i.quantity>i.refunded_quantity ORDER BY o.completed_at DESC,i.id
 """,
            u.getId());
    }

    @GetMapping("/leader/serials/{item}")
    public Object serials(@PathVariable Long item) {
        leader();
        return db.queryForList("SELECT id,serial_code,retired_at FROM instrument_serials WHERE order_item_id=? ORDER BY id",
            item);
    }

    @GetMapping("/warranties/{item}/serials")
    public Object ownedSerials(@PathVariable Long item) {
        var u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        return db.queryForList("SELECT s.id,s.serial_code FROM instrument_serials s JOIN order_items i ON i.id=s.order_item_id JOIN orders o ON o.id=i.order_id WHERE i.id=? AND o.customer_id=? AND s.retired_at IS NULL ORDER BY s.id",
            item, u.getId());
    }

    public record Serial(String serial) {}

    @PostMapping("/leader/serials/{item}")
    @Transactional
    public void serial(@PathVariable Long item, @RequestBody Serial r) {
        leader();
        var s = r.serial() == null ? "" : r.serial().trim();
        if (s.length() < 2 || s.length() > 120 || !s.matches("[A-Za-z0-9._/-]+"))
            throw ErrorUtil.bad("Serial không hợp lệ");
        var line = one("SELECT i.quantity,i.refunded_quantity,o.status FROM order_items i JOIN orders o ON o.id=i.order_id WHERE i.id=? FOR UPDATE",
            item);
        if (!Set.of("PREPARING", "READY_TO_SHIP", "SHIPPING", "DELIVERED").contains(line.get("status")))
            throw ErrorUtil.bad("Đơn chưa đủ điều kiện gán serial");
        if (db.queryForObject("SELECT COUNT(*) FROM instrument_serials WHERE order_item_id=? AND retired_at IS NULL",
            Integer.class, item) >= ((Number) line.get("quantity")).intValue() - ((Number) line.get("refunded_quantity"))
            .intValue())
            throw ErrorUtil.bad("Đã đủ serial");
        db.update("INSERT INTO instrument_serials(order_item_id,serial_code,actor_id) VALUES(?,?,?)", item,
            s, current.get().getId());
        audit.record("CREATE", "serial", item, Map.of(), Map.of("serial", s));
    }

    @GetMapping("/documents/{type}/{id}/download-data")
    @Transactional(readOnly = true)
    public ResponseEntity<Map<String, Object>> downloadData(@PathVariable String type, @PathVariable Long id) throws IOException {
        return PdfDownloadResponse.json(document(type, id).getBody(), "MusicStore-" + type + "-" + id + ".pdf");
    }

    @GetMapping("/documents/{type}/{id}/pdf")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> document(@PathVariable String type, @PathVariable Long id) throws IOException {
        var u = current.get();
        Map<String, Object> row;
        String heading;
        List<Map<String, Object>> items = List.of();
        if (type.equals("stock")) {
            leader();
            row = one("SELECT r.receipt_code,r.status,r.completed_at,r.note,u.full_name AS processed_by FROM stock_receipts r JOIN users u ON u.id=r.created_by WHERE r.id=? AND status='COMPLETED'",
                id);
            heading = "PHIẾU NHẬP KHO";
            items = db.queryForList("SELECT p.name AS product_name,v.sku,i.quantity,i.unit_cost FROM stock_receipt_items i JOIN product_variants v ON v.id=i.variant_id JOIN products p ON p.id=v.product_id WHERE i.receipt_id=?",
                id);
        } else {
            row = one("SELECT c.id,c.kind,c.decision,c.status,c.requested_quantity,c.refund_amount,c.reason,c.inspection,c.decision_note,c.completion_note,c.closed_at, (SELECT u.full_name FROM order_case_events e JOIN users u ON u.id=e.actor_id WHERE e.case_id=c.id AND e.status='CLOSED' ORDER BY e.id DESC LIMIT 1) AS processed_by,(SELECT s.serial_code FROM instrument_serials s WHERE s.id=c.serial_id) AS serial_code,o.order_code,o.customer_id,i.product_name,i.sku FROM order_cases c JOIN orders o ON o.id=c.order_id LEFT JOIN order_items i ON i.id=c.order_item_id WHERE c.id=? AND c.status='CLOSED'",
                id);
            if ("CUSTOMER".equals(u.getRole())) {
                if (!u.getId().equals(((Number) row.get("customer_id")).longValue()))
                    throw ErrorUtil.notFound("Không thấy hồ sơ");
            } else if (!current.staff())
                throw ErrorUtil.forbidden();
            heading = switch (type) {
                case "refund" -> "REFUND".equals(row.get("decision")) ? "PHIẾU HOÀN TIỀN" : null;
                case "exchange" -> "EXCHANGE".equals(row.get("decision")) ? "PHIẾU ĐỔI HÀNG" : null;
                case "warranty" -> "WARRANTY".equals(row.get("kind")) ? "PHIẾU BẢO HÀNH" : null;
                default -> null;
            };
            if (heading == null)
                throw ErrorUtil.bad("Loại chứng từ không phù hợp");
            row.remove("customer_id");
        }
        byte[] bytes = OperationsDocumentPdf.render(type, id, row, items);
        return PdfDownloadResponse.binary(bytes, "MusicStore-" + type + "-" + id + ".pdf");
    }
}
