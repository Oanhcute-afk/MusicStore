package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.*;
import vn.edu.iuh.musicstore.repository.*;
import java.util.*;

@RestController
@RequestMapping("/api/account/view-history")
public class ViewHistoryController {
    private final JdbcTemplate db;
    private final CurrentUser current;
    private final ProductRepository products;
    private final CatalogService catalog;
    public ViewHistoryController(JdbcTemplate db, CurrentUser current, ProductRepository products, CatalogService catalog) {
        this.db = db;
        this.current = current;
        this.products = products;
        this.catalog = catalog;
    }

    private Long customer() {
        var u = current.get();
        if (!"CUSTOMER".equals(u.getRole()))
            throw ErrorUtil.forbidden();
        return u.getId();
    }

    @GetMapping
    public Object list() {
        Long u = customer();
        List<Object> rows = new ArrayList<>();
        for (Long id : db.queryForList("SELECT product_id FROM customer_view_history WHERE user_id=? ORDER BY viewed_at DESC,product_id DESC LIMIT 12",
            Long.class, u))
            products.findById(id).filter(catalog::isVisible).ifPresent(p -> rows.add(catalog.summary(p)));
        return rows;
    }

    @PostMapping("/{id}")
    @Transactional
    public void record(@PathVariable Long id) {
        Long u = customer();
        if (products.findById(id).filter(catalog::isVisible).isEmpty())
            return;
        // Fix logic: kiểm tra cài đặt view_history_enabled (kèm khóa FOR UPDATE) trước khi ghi nhận để tôn trọng quyền tắt theo dõi của khách hàng
        if (Boolean.FALSE.equals(db.queryForObject("SELECT view_history_enabled FROM users WHERE id=? FOR UPDATE",
            Boolean.class, u)))
            return;
        db.update("INSERT INTO customer_view_history(user_id,product_id,viewed_at) VALUES(?,?,CURRENT_TIMESTAMP(6)) ON DUPLICATE KEY UPDATE viewed_at=CURRENT_TIMESTAMP(6)",
            u, id);
        var ids = db.queryForList("SELECT product_id FROM customer_view_history WHERE user_id=? ORDER BY viewed_at DESC,product_id DESC LIMIT 18446744073709551615 OFFSET 12 FOR UPDATE",
            Long.class, u);
        for (Long old : ids)
            db.update("DELETE FROM customer_view_history WHERE user_id=? AND product_id=?", u, old);
    }

    @DeleteMapping
    @Transactional
    public void clear() {
        Long u = customer();
        db.queryForObject("SELECT id FROM users WHERE id=? FOR UPDATE", Long.class, u);
        db.update("DELETE FROM customer_view_history WHERE user_id=?", u);
    }

    @GetMapping("/settings")
    public Object settings() {
        return Map.of("enabled", Boolean.TRUE.equals(db.queryForObject("SELECT view_history_enabled FROM users WHERE id=?",
            Boolean.class, customer())));
    }

    @PutMapping("/settings")
    @Transactional
    public void settings(@RequestBody Map<String, Boolean> body) {
        Long u = customer();
        if (body.get("enabled") == null)
            throw ErrorUtil.bad("Thiếu lựa chọn");
        db.update("UPDATE users SET view_history_enabled=? WHERE id=?", body.get("enabled"), u);
        // Fix logic: khi người dùng tắt lịch sử xem thì phải xóa luôn toàn bộ bản ghi lịch sử xem cũ trong DB
        if (!body.get("enabled"))
            db.update("DELETE FROM customer_view_history WHERE user_id=?", u);
    }
}
