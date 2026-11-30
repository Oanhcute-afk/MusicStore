package vn.edu.iuh.musicstore.controller;

import java.time.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.ErrorUtil;
import vn.edu.iuh.musicstore.service.FinanceCohort;

/** Management reporting by completion cohort, not a statutory accounting ledger. */
@RestController
@RequestMapping("/api/leader/finance")
public class FinancialReportController {
    private final JdbcTemplate db;
    public FinancialReportController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public Object report(@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        LocalDate today = LocalDate.now();
        if (from == null)
            from = today.withDayOfMonth(1);
        if (to == null)
            to = today;
        if (to.isBefore(from) || from.plusYears(5).isBefore(to))
            throw ErrorUtil.bad("Khoảng thời gian không hợp lệ (tối đa 5 năm)");
        // One row per order to avoid multiplying revenue by the number of order items.
        // A delivered order fully refunded by a closed complaint can have no finalized_at.
        var rows = db.queryForList("""
   SELECT DATE_FORMAT(%s,'%%Y-%%m') AS month,COUNT(*) AS orders,
    SUM(o.total_amount) AS gross_revenue,SUM(o.refunded_amount) AS cohort_refunds,
    SUM(o.total_amount-o.refunded_amount) AS revenue,
    SUM(COALESCE(i.known_cost,0)) AS known_cost,SUM(COALESCE(i.unknown_lines,1)) AS unknown_lines
   FROM orders o LEFT JOIN (
    SELECT order_id,SUM(CASE WHEN unit_cost_at_sale IS NOT NULL AND cost_unknown=0 THEN unit_cost_at_sale*quantity+COALESCE(cost_adjustment,0) ELSE 0 END) AS known_cost,
    SUM(CASE WHEN unit_cost_at_sale IS NULL OR cost_unknown=1 THEN 1 ELSE 0 END) AS unknown_lines FROM order_items GROUP BY order_id
   ) i ON i.order_id=o.id
   WHERE %s>=? AND %s<? AND %s
   GROUP BY 1 ORDER BY 1
   """.formatted(FinanceCohort.DATE,
            FinanceCohort.DATE, FinanceCohort.DATE, FinanceCohort.ELIGIBLE), from, to.plusDays(1));
        BigDecimal revenue = BigDecimal.ZERO, gross = BigDecimal.ZERO, refunds = BigDecimal.ZERO, known = BigDecimal.ZERO;
        long unknown = 0;
        List<Map<String, Object>> monthly = new ArrayList<>();
        Map<String, Map<String, Object>> byMonth = new HashMap<>();
        for (var row : rows) {
            revenue = revenue.add(n(row, "revenue"));
            gross = gross.add(n(row, "gross_revenue"));
            refunds = refunds.add(n(row, "cohort_refunds"));
            known = known.add(n(row, "known_cost"));
            unknown += n(row, "unknown_lines").longValue();
            byMonth.put(row.get("month").toString(), row);
        }
        for (YearMonth m = YearMonth.from(from); !m.isAfter(YearMonth.from(to)); m = m.plusMonths(1)) {
            var row = byMonth.getOrDefault(m.toString(), Map.of());
            var x = new LinkedHashMap<String, Object>();
            x.put("month", m.toString());
            x.put("revenue", n(row, "revenue"));
            x.put("cost", n(row, "unknown_lines").signum() == 0 ? n(row, "known_cost") : null);
            x.put("unknownLines", n(row, "unknown_lines"));
            monthly.add(x);
        }
        BigDecimal periodRefunds = db.queryForObject("SELECT COALESCE(SUM(refund_amount),0) FROM order_cases WHERE status='CLOSED' AND closed_at>=? AND closed_at<?",
            BigDecimal.class, from, to.plusDays(1));
        BigDecimal cancellationRefunds = db.queryForObject("SELECT COALESCE(SUM(p.amount),0) FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.status='REFUNDED' AND o.refunded_amount=0 AND p.refunded_at>=? AND p.refunded_at<?",
            BigDecimal.class, from, to.plusDays(1));
        Long unknownRefundDates = db.queryForObject("SELECT COUNT(*) FROM payments p JOIN orders o ON o.id=p.order_id WHERE p.status='REFUNDED' AND o.refunded_amount=0 AND p.refunded_at IS NULL",
            Long.class);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("from", from);
        out.put("to", to);
        out.put("grossRevenue", gross);
        out.put("revenue", revenue);
        out.put("cohortRefunds", refunds);
        out.put("periodCaseRefunds", periodRefunds);
        out.put("periodCancellationRefunds", cancellationRefunds);
        out.put("periodRefunds", periodRefunds.add(cancellationRefunds));
        out.put("unknownRefundDates", unknownRefundDates);
        out.put("knownCost", known);
        out.put("unknownLines", unknown);
        out.put("cost", unknown == 0 ? known : null);
        out.put("profit", unknown == 0 ? revenue.subtract(known) : null);
        out.put("margin", unknown == 0 && revenue.signum() > 0 ? revenue.subtract(known).multiply(BigDecimal.valueOf(100))
            .divide(revenue, 2, RoundingMode.HALF_UP) : null);
        out.put("monthly", monthly);
        return out;
    }

    private static BigDecimal n(Map<String, Object> m, String k) {
        return new BigDecimal(Objects.toString(m.get(k), "0"));
    }
}
