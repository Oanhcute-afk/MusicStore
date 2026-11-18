package vn.edu.iuh.musicstore.controller;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.*;

@RestController
@RequestMapping("/api/admin/loyalty")
public class AdminLoyaltyController {
    private static final BigDecimal MAX_PROGRAM_AMOUNT = new BigDecimal("1000000000");
    private static final BigDecimal MIN_SPEND_PER_POINT = new BigDecimal("1000");
    private static final long MAX_TIER_POINTS = 1000000000L;
    private static final int MAX_REWARD_POINTS = 1000000000;
    private static final int MAX_HISTORY_PAGE = 100000;
    private static final int HISTORY_PAGE_SIZE = 30;

    private final JdbcTemplate db;
    private final LoyaltyLedger ledger;
    private final AuditLog audit;
    public AdminLoyaltyController(JdbcTemplate db, LoyaltyLedger ledger, AuditLog audit) {
        this.db = db;
        this.ledger = ledger;
        this.audit = audit;
    }

    @GetMapping
    public Object overview() {
        return Map.of("program", ledger.program(), "summary", db.queryForMap("SELECT COUNT(*) AS customers,COALESCE(SUM(u.loyalty_points),0) AS available,COALESCE(SUM(a.recovery_points),0) AS recovery FROM users u LEFT JOIN loyalty_accounts a ON a.customer_id=u.id WHERE u.role='CUSTOMER'"),
            "rewards", db.queryForList("SELECT c.id,c.code,c.description,c.discount_type,c.discount_value,c.min_order_amount,c.max_discount,c.usage_limit,c.start_at,c.end_at,c.is_active AS coupon_active,r.points_cost,r.minimum_tier,r.is_active, (SELECT COUNT(*) FROM loyalty_redemptions d WHERE d.coupon_id=c.id) AS redeemed FROM loyalty_rewards r JOIN coupons c ON c.id=r.coupon_id ORDER BY r.points_cost,c.id"));
    }

    @GetMapping("/redemptions")
    public Object history(@RequestParam(defaultValue = "0") int page) {
        int p = Math.max(0, Math.min(MAX_HISTORY_PAGE, page));
        long count = db.queryForObject("SELECT COUNT(*) FROM loyalty_redemptions", Long.class);
        return Map.of("total", count, "items", db.queryForList("SELECT r.id,u.full_name,c.code,r.points_cost,r.created_at FROM loyalty_redemptions r JOIN coupons c ON c.id=r.coupon_id JOIN users u ON u.id=r.customer_id ORDER BY r.id DESC LIMIT " + HISTORY_PAGE_SIZE + " OFFSET ?",
            p * HISTORY_PAGE_SIZE));
    }

    public record Program(BigDecimal spendPerPoint, Long silver, Long gold, Long platinum) {}

    @PutMapping("/program")
    @Transactional
    public void program(@RequestBody Program p) {
        if (p == null || p.spendPerPoint() == null || p.spendPerPoint().compareTo(MIN_SPEND_PER_POINT) < 0
            || p.spendPerPoint().compareTo(MAX_PROGRAM_AMOUNT) > 0 || p.spendPerPoint().scale() > 2
            || p.silver() == null || p.gold() == null || p.platinum() == null || p.silver() < 1 || p.gold() <= p.silver()
            || p.platinum() <= p.gold() || p.platinum() > MAX_TIER_POINTS)
            throw ErrorUtil.bad("Tỷ lệ tích điểm hoặc ngưỡng hạng không hợp lệ");
        var old = db.queryForMap("SELECT * FROM loyalty_program WHERE id=1 FOR UPDATE");
        db.update("UPDATE loyalty_program SET spend_per_point=?,silver_points=?,gold_points=?,platinum_points=? WHERE id=1",
            p.spendPerPoint(), p.silver(), p.gold(), p.platinum());
        audit.record("UPDATE", "loyalty-program", 1L, old, ledger.program());
    }

    public record Reward(String code, String description, String discountType, BigDecimal discountValue, BigDecimal minOrderAmount,
        BigDecimal maxDiscount, Integer usageLimit, LocalDateTime startAt, LocalDateTime endAt, Integer pointsCost, Integer minimumTier) {}

    @PostMapping("/rewards")
    @Transactional
    public void create(@RequestBody Reward r) {
        if (r == null || r.code() == null || !r.code().trim().matches("[A-Za-z0-9_-]{3,40}") || r.description() == null
            || r.description().length() > 300 || !Set.of("FIXED", "PERCENT").contains(Objects.toString(r.discountType(),
            "")) || r.discountValue() == null || r.discountValue().signum() <= 0 || r.discountValue().compareTo(MAX_PROGRAM_AMOUNT) > 0
            || ("PERCENT".equals(r.discountType()) && r.discountValue().compareTo(BigDecimal.valueOf(100)) > 0)
            || !validAmount(r.minOrderAmount()) || (r.maxDiscount() != null && !validAmount(r.maxDiscount()))
            || (r.usageLimit() != null && r.usageLimit() < 1) || r.startAt() == null || r.endAt() == null || !r.endAt()
            .isAfter(r.startAt()) || !r.endAt().isAfter(LocalDateTime.now()) || !validPoints(r.pointsCost()))
            throw ErrorUtil.bad("Thông tin phần thưởng không hợp lệ");
        String code = r.code().trim().toUpperCase(Locale.ROOT);
        if (db.queryForObject("SELECT COUNT(*) FROM coupons WHERE code=?", Long.class, code) > 0)
            throw ErrorUtil.bad("Mã coupon đã tồn tại; tạo mã mới cho chương trình thành viên");
        try {
            db.update("INSERT INTO coupons(code,description,discount_type,discount_value,min_order_amount,max_discount,usage_limit,start_at,end_at,is_active) VALUES(?,?,?,?,?,?,?,?,?,1)",
                code, r.description(), r.discountType(), r.discountValue(), r.minOrderAmount(), r.maxDiscount(),
                r.usageLimit(), r.startAt(), r.endAt());
        } catch (org.springframework.dao.DuplicateKeyException ex) {
            throw ErrorUtil.bad("Mã coupon đã tồn tại");
        }
        Long id = db.queryForObject("SELECT id FROM coupons WHERE code=?", Long.class, code);
        db.update("INSERT INTO loyalty_rewards(coupon_id,points_cost,is_active,minimum_tier) VALUES(?,?,1,?)", id, r.pointsCost(), tier(r.minimumTier()));
        audit.record("CREATE", "loyalty-reward", id, Map.of(), Map.of("code", code, "pointsCost", r.pointsCost()));
    }

    private boolean validAmount(BigDecimal v) {
        return v != null && v.signum() >= 0 && v.compareTo(MAX_PROGRAM_AMOUNT) <= 0 && v.scale() <= 2;
    }

    private boolean validPoints(Integer n) {
        return n != null && n > 0 && n <= MAX_REWARD_POINTS;
    }

    private int tier(Integer value) {
        if (value == null) return 0;
        if (value < 0 || value > 3) throw ErrorUtil.bad("Hạng không hợp lệ");
        return value;
    }

    public record Update(Integer pointsCost, Boolean active, Integer minimumTier) {}

    @PutMapping("/rewards/{id}")
    @Transactional
    public void update(@PathVariable long id, @RequestBody Update r) {
        if (r == null || !validPoints(r.pointsCost()) || r.active() == null)
            throw ErrorUtil.bad("Điểm đổi hoặc trạng thái không hợp lệ");
        var rows = db.queryForList("SELECT * FROM loyalty_rewards WHERE coupon_id=? FOR UPDATE", id);
        if (rows.isEmpty())
            throw ErrorUtil.notFound("Không tìm thấy phần thưởng");
        db.update("UPDATE loyalty_rewards SET points_cost=?,is_active=?,minimum_tier=? WHERE coupon_id=?", r.pointsCost(),
            r.active(), r.minimumTier() == null ? rows.get(0).get("minimum_tier") : tier(r.minimumTier()), id);
        audit.record("UPDATE", "loyalty-reward", id, rows.get(0), Map.of("pointsCost", r.pointsCost(), "active",
            r.active()));
    }
}
