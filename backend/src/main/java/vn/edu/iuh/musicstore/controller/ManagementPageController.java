package vn.edu.iuh.musicstore.controller;

import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.model.*;
import vn.edu.iuh.musicstore.service.*;
import java.util.*;

/** SQL filtering/count/limit, with a fixed allowlist of resources and bound values. */
@RestController
@RequestMapping("/api")
public class ManagementPageController {
    private static final String DEFAULT_PAGE_SIZE = "20";
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_SEARCH_LENGTH = 150;

    private final JdbcTemplate db;
    private final EntityManager em;
    private final CurrentUser current;
    public ManagementPageController(JdbcTemplate db, EntityManager em, CurrentUser current) {
        this.db = db;
        this.em = em;
        this.current = current;
    }

    @GetMapping("/admin/manage/products/page")
    @Transactional(readOnly = true)
    public Object products(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long categoryId,
    @RequestParam(required = false) Long brandId, @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String stock,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        var w = new Where(" FROM products x LEFT JOIN categories c ON c.id=x.category_id LEFT JOIN brands b ON b.id=x.brand_id LEFT JOIN (SELECT product_id,SUM(stock_quantity) qty FROM product_variants WHERE is_active=1 GROUP BY product_id) v ON v.product_id=x.id WHERE 1=1");
        w.search(q, "x.name,x.sku_code,c.name,b.name,CAST(x.id AS CHAR)");
        if (categoryId != null)
            w.add("x.category_id=?", categoryId);
        if (brandId != null)
            w.add("x.brand_id=?", brandId);
        if ("active".equals(status) || "inactive".equals(status))
            w.add("x.is_active=?", "active".equals(status));
        switch (stock) {
            case "out" -> w.add("COALESCE(v.qty,0)=0");
            case "low" -> w.add("COALESCE(v.qty,0) BETWEEN 1 AND 5");
            case "available" -> w.add("COALESCE(v.qty,0)>5");
            default -> {}
        }
        return result(w, "x.id AS id,COALESCE(v.qty,0) AS availableStock,c.name AS categoryName,b.name AS brandName",
            "x.id ASC", page, size, r -> {
            Product p = em.find(Product.class, id(r));
            var map = new LinkedHashMap<String, Object>();
            map.put("product", p);
            map.putAll(r);
            return map;
        });
    }

    @GetMapping("/admin/manage/variants/page")
    @Transactional(readOnly = true)
    public Object variants(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Long categoryId,
    @RequestParam(required = false) Long brandId, @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "") String stock,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        var w = new Where(" FROM product_variants x LEFT JOIN products p ON p.id=x.product_id WHERE 1=1");
        w.search(q, "x.sku,x.variant_name,x.color,p.name,p.sku_code,CAST(x.id AS CHAR)");
        if (categoryId != null)
            w.add("p.category_id=?", categoryId);
        if (brandId != null)
            w.add("p.brand_id=?", brandId);
        if ("active".equals(status) || "inactive".equals(status))
            w.add("x.is_active=?", "active".equals(status));
        switch (stock) {
            case "out" -> w.add("COALESCE(x.stock_quantity,0)=0");
            case "low" -> w.add("COALESCE(x.stock_quantity,0) BETWEEN 1 AND 5");
            case "available" -> w.add("COALESCE(x.stock_quantity,0)>5");
            default -> {}
        }
        return result(w, "x.id AS id,x.unit_cost AS unitCost,p.name AS productName",
            "x.id ASC", page, size, r -> {
            ProductVariant v = em.find(ProductVariant.class, id(r));
            var map = new LinkedHashMap<String, Object>();
            map.put("variant", v);
            map.put("unitCost", v != null ? v.getUnitCost() : r.get("unitCost"));
            map.put("productName", r.get("productName"));
            return map;
        });
    }

    @GetMapping("/admin/users/page")
    @Transactional(readOnly = true)
    public Object users(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String role,
    @RequestParam(defaultValue = "") String status, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        var w = new Where(" FROM users x WHERE 1=1");
        w.search(q, "x.username,x.full_name,x.phone,x.email,x.employee_code");
        if (!role.isBlank())
            w.add("x.role=?", role);
        if (!status.isBlank())
            w.add("x.is_active=?", "active".equals(status));
        return result(w, "x.id AS id", "x.id DESC", page, size, r -> AuthController.safe(em.find(User.class,
            id(r))));
    }

    private static final String ATTENTION = "x.status IN ('PENDING','CANCEL_REQUESTED','INFO_INVALID') AND (x.payment_method='COD' OR x.status<>'PENDING' OR EXISTS(SELECT 1 FROM payments p WHERE p.order_id=x.id AND p.status='PAID'))";

    @GetMapping("/staff/orders/page")
    @Transactional(readOnly = true)
    public Object orders(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String status,
    @RequestParam(defaultValue = "false") boolean attention, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        var w = new Where(" FROM orders x WHERE 1=1");
        w.search(q, "x.order_code,x.recipient_name,x.recipient_phone,x.status,CAST(x.id AS CHAR)");
        if (attention)
            w.add(ATTENTION);
        if ("COMPLETED".equals(status))
            w.add("x.status='DELIVERED' AND x.finalized_at IS NOT NULL");
        else if ("DELIVERED".equals(status))
            w.add("x.status='DELIVERED' AND x.finalized_at IS NULL");
        else if ("REFUNDED_ALL".equals(status))
            w.add("x.status='CANCELLED' AND x.completed_at IS NOT NULL AND x.refunded_amount>0");
        else if ("REFUNDED_PART".equals(status))
            w.add("x.status='DELIVERED' AND x.refunded_amount>0");
        else if ("EXPIRED".equals(status))
            w.add("x.status='CANCELLED' AND x.cancel_reason LIKE 'Quá 10 phút%'");
        else if ("CANCELLED".equals(status))
            w.add("x.status='CANCELLED' AND NOT (x.completed_at IS NOT NULL AND x.refunded_amount>0) AND COALESCE(x.cancel_reason,'') NOT LIKE 'Quá 10 phút%'");
        else if (!status.isBlank())
            w.add("x.status=?", status);
        var out = result(w, "x.id AS id", "x.created_at DESC,x.id DESC", page, size, r -> em.find(Order.class,
            id(r)));
        out.put("attentionCount", db.queryForObject("SELECT COUNT(*) FROM orders x WHERE " + ATTENTION, Long.class));
        return out;
    }

    @GetMapping("/staff/shipments/page")
    @Transactional(readOnly = true)
    public Object shipments(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String status,
    @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        var u = current.get();
        var w = new Where(" FROM shipments x JOIN orders o ON o.id=x.order_id LEFT JOIN users u ON u.id=x.assigned_staff_id WHERE 1=1");
        // Fix logic: lọc danh sách vận chuyển theo assigned_staff_id khi role là STAFF để nhân viên không thấy đơn giao của người khác
        if ("STAFF".equals(u.getRole()))
            w.add("x.assigned_staff_id=?", u.getId());
        w.search(q, "x.tracking_code,o.order_code,o.recipient_name,u.full_name");
        if (!status.isBlank())
            w.add("x.status=?", status);
        return result(w, "x.id AS id,x.order_id AS orderId,o.order_code AS orderCode,u.full_name AS staffName",
            "x.created_at DESC,x.id DESC", page, size, r -> {
            var map = new LinkedHashMap<String, Object>();
            map.put("shipment", em.find(Shipment.class, id(r)));
            map.putAll(r);
            return map;
        });
    }

    @GetMapping("/staff/shipments/ready-orders")
    @Transactional(readOnly = true)
    public Object ready(@RequestParam(defaultValue = "") String q) {
        if (!Set.of("ADMIN", "STAFF_LEADER").contains(current.get().getRole()))
            throw ErrorUtil.forbidden();
        var w = new Where(" FROM orders x WHERE x.status='READY_TO_SHIP' AND NOT EXISTS(SELECT 1 FROM shipments s WHERE s.order_id=x.id AND s.status<>'CANCELLED')");
        w.search(q, "x.order_code,x.recipient_name");
        return db.queryForList("SELECT x.id,x.order_code AS orderCode,x.status,x.recipient_name AS recipientName,x.total_amount AS totalAmount"
            + w.sql + " ORDER BY x.created_at DESC,x.id DESC LIMIT 100", w.args.toArray());
    }

    @GetMapping("/staff/reviews/page")
    @Transactional(readOnly = true)
    public Object reviews(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String status,
    @RequestParam(defaultValue = "0") int rating, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = DEFAULT_PAGE_SIZE) int size) {
        var w = new Where(" FROM reviews x JOIN products p ON p.id=x.product_id JOIN users u ON u.id=x.customer_id WHERE 1=1");
        w.search(q, "p.name,u.full_name,x.content,CAST(x.id AS CHAR)");
        if (!status.isBlank())
            w.add("x.is_visible=?", "visible".equals(status));
        if (rating >= 1 && rating <= 5)
            w.add("x.rating=?", rating);
        return result(w, "x.id AS id,p.name AS productName,u.full_name AS customerName", "x.created_at DESC,x.id DESC",
            page, size, r -> {
            var m = new LinkedHashMap<String, Object>();
            m.put("review", em.find(Review.class, id(r)));
            m.putAll(r);
            return m;
        });
    }

    private static long id(Map<String, Object> r) {
        return ((Number) r.get("id")).longValue();
    }

    private Map<String, Object> result(Where w, String fields, String sort, int requested, int size, java.util.function.Function<Map<String,
        Object>, Object> map) {
        size = Math.max(1, Math.min(MAX_PAGE_SIZE, size));
        long count = Objects.requireNonNull(db.queryForObject("SELECT COUNT(*)" + w.sql, Long.class, w.args.toArray()));
        long pages = (count + size - 1) / size;
        int page = (int) Math.max(0, Math.min(requested, Math.max(0, pages - 1)));
        var args = new ArrayList<>(w.args);
        args.add(size);
        args.add((long) page * size);
        var rows = db.queryForList("SELECT " + fields + w.sql + " ORDER BY " + sort + " LIMIT ? OFFSET ?",
            args.toArray());
        var out = new LinkedHashMap<String, Object>();
        out.put("items", rows.stream().map(map).toList());
        out.put("total", count);
        out.put("page", page);
        out.put("size", size);
        out.put("pages", pages);
        return out;
    }

    private static class Where {
        String sql;
        List<Object> args = new ArrayList<>();
        Where(String base) {
            sql = base;
        }

        void add(String condition, Object... values) {
            sql += " AND " + condition;
            args.addAll(Arrays.asList(values));
        }

        void search(String q, String fields) {
            if (q == null || q.isBlank())
                return;
            String needle = q.trim().substring(0, Math.min(MAX_SEARCH_LENGTH, q.trim().length())).replace("!", "!!").replace("%",
                "!%").replace("_", "!_");
            String[] columns = fields.split(",");
            sql += " AND (" + String.join(" OR ", Arrays.stream(columns).map(c -> c + " LIKE ? ESCAPE '!'").toList())
                + ")";
            for (String ignored : columns)
                args.add("%" + needle + "%");
        }
    }
}
