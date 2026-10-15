package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.*;
import vn.edu.iuh.musicstore.service.*;

@RestController
@RequestMapping("/api/leader/dashboard")
public class LeaderDashboardController {
    private final JdbcTemplate db;
    public LeaderDashboardController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping
    public Object dashboard(@RequestParam(defaultValue = "month") String period) {
        LocalDate today = LocalDate.now(), end = today.plusDays(1), start = switch (period) {
            case "month" -> today.withDayOfMonth(1);
            case "quarter" -> today.withMonth(((today.getMonthValue() - 1) / 3) * 3 + 1).withDayOfMonth(1);
            case "year" -> today.withDayOfYear(1);
            default -> throw ErrorUtil.bad("Khoảng thời gian không hợp lệ");
        };
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("period", period);
        out.put("from", start);
        out.put("to", today);
        out.put("orders", db.queryForObject("SELECT COUNT(*) FROM orders WHERE created_at>=? AND created_at<?",
            Long.class, start, end));
        out.put("revenue", db.queryForObject("SELECT COALESCE(SUM(o.total_amount-o.refunded_amount),0) FROM orders o WHERE "
            + FinanceCohort.ELIGIBLE + " AND " + FinanceCohort.DATE + ">=? AND " + FinanceCohort.DATE + "<?",
            java.math.BigDecimal.class, start, end));
        out.put("lowStock", db.queryForObject("SELECT COUNT(*) FROM product_variants v JOIN products p ON p.id=v.product_id JOIN categories c ON c.id=p.category_id LEFT JOIN brands b ON b.id=p.brand_id WHERE v.is_active=1 AND p.is_active=1 AND c.is_active=1 AND (p.brand_id IS NULL OR b.is_active=1) AND v.stock_quantity<=v.reorder_min",
            Long.class));
        out.put("pending", db.queryForObject("SELECT COUNT(*) FROM orders o WHERE o.status IN ('PENDING','CANCEL_REQUESTED','INFO_INVALID') AND (o.payment_method='COD' OR o.status<>'PENDING' OR EXISTS(SELECT 1 FROM payments p WHERE p.order_id=o.id AND p.status='PAID'))",
            Long.class));
        out.put("complaints", db.queryForObject("SELECT COUNT(*) FROM order_cases WHERE status<>'CLOSED'",
            Long.class));
        out.put("newComplaints", db.queryForObject("SELECT COUNT(*) FROM order_cases WHERE status='SUBMITTED'",
            Long.class));
        out.put("statuses", db.queryForList("SELECT CASE WHEN status='CANCELLED' AND completed_at IS NOT NULL AND refunded_amount>0 THEN 'REFUNDED_ALL' WHEN status='CANCELLED' AND cancel_reason LIKE 'Quá 10 phút%' THEN 'EXPIRED' WHEN status='DELIVERED' AND refunded_amount>0 THEN 'REFUNDED_PART' WHEN status='DELIVERED' AND finalized_at IS NOT NULL THEN 'COMPLETED' ELSE status END AS status,COUNT(*) AS count FROM orders WHERE created_at>=? AND created_at<? GROUP BY 1",
            start, end));
        var from = today.withDayOfMonth(1).minusMonths(5);
        var rows = db.queryForList("SELECT DATE_FORMAT(" + FinanceCohort.DATE + ",'%Y-%m') AS month, SUM(o.total_amount-o.refunded_amount) AS revenue FROM orders o WHERE "
            + FinanceCohort.ELIGIBLE + " AND " + FinanceCohort.DATE + ">=? AND " + FinanceCohort.DATE + "<? GROUP BY 1 ORDER BY 1",
            from, end);
        Map<String, Object> months = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++)
            months.put(YearMonth.from(from.plusMonths(i)).toString(), 0);
        for (var row : rows)
            months.put(String.valueOf(row.get("month")), row.get("revenue"));
        out.put("monthly", months);
        return out;
    }
}
