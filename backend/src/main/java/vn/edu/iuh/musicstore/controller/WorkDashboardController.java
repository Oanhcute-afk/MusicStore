package vn.edu.iuh.musicstore.controller;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.service.*;

/** Work queue uses existing status history timestamps, never creates or transitions orders. */
@RestController
@RequestMapping("/api/staff/work-dashboard")
public class WorkDashboardController {
    private final JdbcTemplate db;
    private final CurrentUser current;
    public WorkDashboardController(JdbcTemplate db, CurrentUser current) {
        this.db = db;
        this.current = current;
    }

    private static final int LIMIT = 100;
    // Query each table family independently: UNION of status/task strings across
    // MariaDB tables with different collations can fail even when no work exists.
    static final String ORDERS = """
            SELECT CASE WHEN o.status='READY_TO_SHIP' THEN 'ready' ELSE 'orders' END AS tab,o.id,o.order_code AS code,o.status AS state,
              CASE o.status WHEN 'PENDING' THEN 'Xác nhận đơn' WHEN 'CONFIRMED' THEN 'Bắt đầu chuẩn bị hàng'
                WHEN 'PREPARING' THEN 'Hoàn thành chuẩn bị hàng' WHEN 'INFO_INVALID' THEN 'Bổ sung thông tin'
                WHEN 'CANCEL_REQUESTED' THEN CASE WHEN o.cancel_request_origin='STAFF' THEN 'Duyệt đề nghị hủy của nhân viên' ELSE 'Xử lý yêu cầu hủy' END ELSE 'Lập đơn vận chuyển' END AS task,
              TIMESTAMPDIFF(MINUTE,NOW(6),TIMESTAMPADD(HOUR,CASE o.status WHEN 'PENDING' THEN 2 WHEN 'CONFIRMED' THEN 4 WHEN 'PREPARING' THEN 24 WHEN 'CANCEL_REQUESTED' THEN 4 WHEN 'INFO_INVALID' THEN 24 ELSE 4 END,
              GREATEST(o.created_at,COALESCE((SELECT MAX(h.changed_at) FROM order_status_history h WHERE h.order_id=o.id AND BINARY h.new_status=BINARY o.status),o.created_at),
                CASE WHEN o.status='PENDING' THEN COALESCE((SELECT MAX(p.paid_at) FROM payments p WHERE p.order_id=o.id AND p.status='PAID'),o.created_at) ELSE o.created_at END))) AS remaining_minutes
            FROM orders o WHERE o.status IN ('PENDING','CONFIRMED','PREPARING','INFO_INVALID','CANCEL_REQUESTED','READY_TO_SHIP')
            AND (o.status='CANCEL_REQUESTED' OR o.payment_method='COD' OR EXISTS(SELECT 1 FROM payments p WHERE p.order_id=o.id AND p.status='PAID'))
            AND (o.status<>'CANCEL_REQUESTED' OR COALESCE(o.cancel_request_origin,'')<>'STAFF' OR ?=1)
            AND (o.status<>'READY_TO_SHIP' OR (?=1 AND NOT EXISTS(SELECT 1 FROM shipments s WHERE s.order_id=o.id AND s.status<>'CANCELLED')))
            AND (?=1 OR o.processing_staff_id IS NULL OR o.processing_staff_id=?)
            """;
    static final String CASES = """
            SELECT 'cases' AS tab,c.id,o.order_code AS code,c.status AS state,
              CONCAT(CASE c.kind WHEN 'WARRANTY' THEN 'Bảo hành: ' ELSE 'Khiếu nại: ' END,CASE WHEN c.status IN ('SUBMITTED','RECEIVED') AND (SELECT e.status FROM order_case_events e WHERE e.case_id=c.id AND e.status IN ('CANCEL_REQUEST','CANCEL_APPROVED','CANCEL_REJECTED') ORDER BY e.id DESC LIMIT 1)='CANCEL_REQUEST' THEN 'xác nhận hủy' WHEN c.status='SUBMITTED' THEN 'tiếp nhận' WHEN c.status='RECEIVED' THEN 'kiểm tra' WHEN c.status='INSPECTED' THEN 'quyết định phương án' ELSE 'hoàn tất xử lý' END) AS task,
              TIMESTAMPDIFF(MINUTE,NOW(6),TIMESTAMPADD(HOUR,CASE c.status WHEN 'SUBMITTED' THEN 4 WHEN 'RECEIVED' THEN 24 WHEN 'INSPECTED' THEN 24 ELSE 72 END,
                 COALESCE((SELECT MAX(e.created_at) FROM order_case_events e WHERE e.case_id=c.id AND BINARY e.status=BINARY c.status),c.created_at))) AS remaining_minutes
            FROM order_cases c JOIN orders o ON o.id=c.order_id WHERE c.status IN ('SUBMITTED','RECEIVED','INSPECTED','DECIDED') AND (?=1 OR (c.status='SUBMITTED' AND COALESCE((SELECT e.status FROM order_case_events e WHERE e.case_id=c.id AND e.status IN ('CANCEL_REQUEST','CANCEL_APPROVED','CANCEL_REJECTED') ORDER BY e.id DESC LIMIT 1),'')<>'CANCEL_REQUEST'))
            """;
    static final String SHIPMENTS = """
            SELECT 'shipments' AS tab,s.id,o.order_code AS code,s.status AS state,
              CASE s.status WHEN 'WAITING' THEN 'Bắt đầu giao hàng' WHEN 'SHIPPING' THEN 'Theo dõi giao hàng' ELSE CASE WHEN s.retry_approved=1 THEN 'Thực hiện giao lại' ELSE 'Lên lịch giao lại' END END AS task,
              TIMESTAMPDIFF(MINUTE,NOW(6),CASE WHEN s.status='WAITING_REDELIVERY' AND s.retry_approved=1 AND s.retry_at IS NOT NULL THEN s.retry_at
                WHEN s.status='SHIPPING' THEN TIMESTAMPADD(DAY,COALESCE(o.delivery_max_days,7),COALESCE(s.shipped_at,s.created_at))
                ELSE TIMESTAMPADD(HOUR,4,COALESCE((SELECT MAX(h.changed_at) FROM order_status_history h WHERE h.order_id=o.id AND BINARY h.new_status=BINARY o.status),s.created_at)) END) AS remaining_minutes
            FROM shipments s JOIN orders o ON o.id=s.order_id WHERE s.status IN ('WAITING','SHIPPING','WAITING_REDELIVERY','FAILED')
            AND (?=1 OR (s.assigned_staff_id=? AND (s.status<>'WAITING_REDELIVERY' OR s.retry_approved=1)))
            
            """;
    private record QueueQuery(String sql, Object[] args) {}

    @GetMapping
    @Transactional(readOnly = true)
    public Object work() {
        var user = current.get();
        boolean leader = Set.of("ADMIN", "STAFF_LEADER").contains(user.getRole());
        if (!leader && !"STAFF".equals(user.getRole()))
            throw ErrorUtil.forbidden();
        int leaderFlag = leader ? 1 : 0;
        var queries = List.of(new QueueQuery(ORDERS, new Object[] {
            leaderFlag, leaderFlag, leaderFlag, user.getId()
        }),
            new QueueQuery(CASES, new Object[] {
            leaderFlag
        }),
            new QueueQuery(SHIPMENTS, new Object[] {
            leaderFlag, user.getId()
        }));
        long pending = 0, soon = 0, overdue = 0;
        var candidates = new ArrayList<Map<String, Object>>();
        for (var query : queries) {
            String source = " FROM (" + query.sql() + ") AS work_queue";
            var counts = db.queryForMap("SELECT COUNT(*) AS pending,COALESCE(SUM(remaining_minutes BETWEEN 0 AND 120),0) AS soon,COALESCE(SUM(remaining_minutes<0),0) AS overdue"
                + source, query.args());
            pending += number(counts, "pending");
            soon += number(counts, "soon");
            overdue += number(counts, "overdue");
            // Keep only the top N per source; no lower-ranked row can be in global top N.
            candidates.addAll(db.queryForList("SELECT *" + source + " ORDER BY remaining_minutes ASC,tab,id LIMIT "
                + LIMIT, query.args()));
        }
        var items = prioritize(candidates);
        return Map.of("summary", Map.of("pending", pending, "soon", soon, "overdue", overdue), "items", items,
            "limit", LIMIT);
    }

    static long number(Map<String, Object> row, String key) {
        Object value = row.get(key);
        if (value instanceof Number n)
            return n.longValue();
        if (value == null)
            return 0;
        return Long.parseLong(value.toString());
    }

    static List<Map<String, Object>> prioritize(List<Map<String, Object>> rows) {
        return rows.stream().sorted(Comparator
            .comparingLong((Map<String, Object> r) -> number(r, "remaining_minutes"))
            .thenComparing(r -> String.valueOf(r.get("tab")))
            .thenComparingLong(r -> number(r, "id"))).limit(LIMIT).toList();
    }
}
