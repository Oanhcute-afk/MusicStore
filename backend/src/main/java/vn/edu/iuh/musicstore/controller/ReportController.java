package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;
import vn.edu.iuh.musicstore.service.FinanceCohort;

@RestController
@RequestMapping({
    "/api/admin/reports", "/api/leader/reports"
})
public class ReportController {
    private final JdbcTemplate db;
    public ReportController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping
    public Object report(@RequestParam(defaultValue = "overview") String kind) {
        String sql = switch (kind) {
            case "revenue" -> "SELECT DATE_FORMAT(" + FinanceCohort.DATE + ",'%Y-%m') AS revenue_month, COUNT(*) AS finalized_orders, SUM(o.total_amount-o.refunded_amount) AS revenue FROM orders o WHERE "
                + FinanceCohort.ELIGIBLE + " AND " + FinanceCohort.DATE + " IS NOT NULL GROUP BY 1 ORDER BY 1 DESC";
            case "best" -> "SELECT * FROM vw_best_selling_products ORDER BY sold_quantity DESC";
            case "stock" -> "SELECT * FROM vw_product_stock ORDER BY total_stock ASC";
            case "orders" -> "SELECT * FROM vw_order_summary ORDER BY created_at DESC";
            case "overview" -> "SELECT status,COUNT(*) AS number_of_orders,SUM(total_amount) AS total_amount FROM orders GROUP BY status";
            default -> throw vn.edu.iuh.musicstore.service.ErrorUtil.bad("Loại báo cáo không tồn tại");
        };
        return db.queryForList(sql);
    }
}
