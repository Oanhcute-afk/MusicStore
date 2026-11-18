package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.*;
import java.util.*;

@RestController
@RequestMapping("/api/account/loyalty")
public class LoyaltyController {
    private final JdbcTemplate db;
    private final CurrentUser current;
    private final LoyaltyLedger ledger;
    public LoyaltyController(JdbcTemplate db, CurrentUser current, LoyaltyLedger ledger) {
        this.db = db;
        this.current = current;
        this.ledger = ledger;
    }

    private long customer() {
        var u = current.get();
        if (!"CUSTOMER".equals(u.getRole()) || !Boolean.TRUE.equals(u.getIsActive()))
            throw ErrorUtil.forbidden();
        return u.getId();
    }

    @GetMapping
    public Object overview() {
        long id = customer();
        var balance = ledger.read(id);
        var history = db.queryForList("SELECT id,delta,balance_after,created_at,event_kind,order_code,coupon_code,rank_delta,recovery_after FROM loyalty_point_history WHERE customer_id=? ORDER BY id DESC LIMIT 100",
            id);
        var rewards = db.queryForList("SELECT c.id,c.code,c.description,c.discount_type,c.discount_value,c.max_discount,c.min_order_amount,c.end_at,r.points_cost,r.minimum_tier,EXISTS(SELECT 1 FROM customer_coupons w WHERE w.customer_id=? AND w.coupon_id=c.id) AS owned,(c.usage_limit IS NOT NULL AND c.usage_limit<=(SELECT COUNT(*) FROM customer_coupons cc WHERE cc.coupon_id=c.id)) AS exhausted FROM loyalty_rewards r JOIN coupons c ON c.id=r.coupon_id WHERE r.is_active=1 AND c.is_active=1 AND NOW() BETWEEN c.start_at AND c.end_at ORDER BY r.points_cost,c.id",
            id);
        return Map.of("points", balance.points(), "earned", balance.rank(), "recovery", balance.recovery(),
            "program", ledger.program(), "history", history, "rewards", rewards, "tier", ledger.tier(id));
    }

    public record Redeem(Long couponId) {}

    @PostMapping("/redeem")
    @Transactional
    public Object redeem(@RequestBody Redeem req) {
        long id = customer();
        if (req == null || req.couponId() == null)
            throw ErrorUtil.bad("Chọn phần thưởng");
        int points = db.queryForObject("SELECT loyalty_points FROM users WHERE id=? FOR UPDATE", Integer.class,
            id);
        var rows = db.queryForList("SELECT r.points_cost,r.minimum_tier,c.code,c.usage_limit FROM loyalty_rewards r JOIN coupons c ON c.id=r.coupon_id WHERE c.id=? AND r.is_active=1 AND c.is_active=1 AND NOW() BETWEEN c.start_at AND c.end_at FOR UPDATE",
            req.couponId());
        if (rows.isEmpty())
            throw ErrorUtil.bad("Phần thưởng không còn khả dụng");
        var r = rows.get(0);
        if (ledger.tier(id).level() < ((Number) r.get("minimum_tier")).intValue())
            throw ErrorUtil.bad("Phần thưởng dành cho hạng thành viên cao hơn");
        if (db.queryForObject("SELECT COUNT(*) FROM customer_coupons WHERE customer_id=? AND coupon_id=?",
            Integer.class, id, req.couponId()) > 0)
            throw ErrorUtil.bad("Bạn đã đổi mã này");
        int cost = ((Number) r.get("points_cost")).intValue();
        if (cost <= 0 || points < cost)
            throw ErrorUtil.bad("Bạn chưa đủ điểm");
        if (r.get("usage_limit") != null && db.queryForObject("SELECT COUNT(*) FROM customer_coupons WHERE coupon_id=?",
            Long.class, req.couponId()) >= ((Number) r.get("usage_limit")).longValue())
            throw ErrorUtil.bad("Phần thưởng đã hết lượt đổi");
        var next = ledger.change(id, -cost, "REDEEM", null, Objects.toString(r.get("code")));
        db.update("INSERT INTO customer_coupons(customer_id,coupon_id,claimed_at) VALUES(?,?,NOW(6))", id,
            req.couponId());
        db.update("INSERT INTO loyalty_redemptions(customer_id,coupon_id,points_cost) VALUES(?,?,?)", id, req.couponId(),
            cost);
        return Map.of("points", next.points(), "code", r.get("code"));
    }

    @GetMapping("/redemptions")
    public Object redemptions() {
        return db.queryForList("SELECT c.code,r.points_cost,r.created_at FROM loyalty_redemptions r JOIN coupons c ON c.id=r.coupon_id WHERE r.customer_id=? ORDER BY r.id DESC LIMIT 100",
            customer());
    }
}
