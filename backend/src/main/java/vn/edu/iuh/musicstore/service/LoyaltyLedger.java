package vn.edu.iuh.musicstore.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** All point mutations run in the caller's order/redemption transaction. */
@Service
public class LoyaltyLedger {
    private final JdbcTemplate db;
    public LoyaltyLedger(JdbcTemplate db) {
        this.db = db;
    }

    public record Balance(int points, long rank, long recovery) {}

    public static Balance apply(Balance old, int delta, boolean rankChange) {
        long rank = rankChange ? Math.max(0, Math.addExact(old.rank(), delta)) : old.rank();
        if (delta >= 0) {
            long covered = Math.min(old.recovery(), delta);
            return new Balance(Math.toIntExact(Math.addExact(old.points(), delta - covered)), rank, old.recovery() - covered);
        }
        long debit = -(long) delta;
        if (!rankChange && (old.recovery() > 0 || debit > old.points()))
            throw ErrorUtil.bad("Bạn chưa đủ điểm khả dụng");
        long available = Math.min(old.points(), debit);
        return new Balance(Math.toIntExact(old.points() - available), rank, Math.addExact(old.recovery(), debit - available));
    }

    public Map<String, Object> program() {
        return db.queryForMap("SELECT spend_per_point,silver_points,gold_points,platinum_points FROM loyalty_program WHERE id=1");
    }

    public record Tier(int level, String name, int bonusPercent, BigDecimal shippingAllowance) {}

    public static Tier tier(long rank, Map<String, Object> program) {
        if (rank >= ((Number) program.get("platinum_points")).longValue()) return new Tier(3, "Platinum", 30, BigDecimal.valueOf(20000));
        if (rank >= ((Number) program.get("gold_points")).longValue()) return new Tier(2, "Gold", 20, BigDecimal.valueOf(10000));
        if (rank >= ((Number) program.get("silver_points")).longValue()) return new Tier(1, "Silver", 10, BigDecimal.ZERO);
        return new Tier(0, "Bronze", 0, BigDecimal.ZERO);
    }

    public Tier tier(long customer) { return tier(read(customer).rank(), program()); }

    public static BigDecimal shippingBenefit(Tier tier, ShippingRules.Quote quote, boolean ordinaryOnly) {
        return quote == null || !ordinaryOnly ? BigDecimal.ZERO : tier.shippingAllowance().min(quote.fee()).max(BigDecimal.ZERO);
    }

    public static boolean ordinary(ShippingRules.Line line) {
        return java.util.Set.of("SMALL", "REGULAR").contains(ShippingRules.group(line.product()));
    }

    public BigDecimal rate() {
        return (BigDecimal) program().get("spend_per_point");
    }

    public static int points(BigDecimal amount, BigDecimal rate) {
        return points(amount, rate, 0);
    }

    public static int points(BigDecimal amount, BigDecimal rate, Integer bonusPercent) {
        int bonus = bonusPercent == null ? 0 : bonusPercent;
        return amount.max(BigDecimal.ZERO).multiply(BigDecimal.valueOf(100L + bonus))
            .divide((rate == null ? new BigDecimal("100000") : rate).multiply(BigDecimal.valueOf(100)), 0, RoundingMode.DOWN).intValueExact();
    }

    public Balance read(long customer) {
        var r = db.queryForMap("SELECT u.loyalty_points,COALESCE(a.rank_points,u.loyalty_points) AS rank_points,COALESCE(a.recovery_points,0) AS recovery_points FROM users u LEFT JOIN loyalty_accounts a ON a.customer_id=u.id WHERE u.id=?",
            customer);
        return balance(r);
    }

    private static Balance balance(Map<String, Object> r) {
        return new Balance(((Number) r.get("loyalty_points")).intValue(), ((Number) r.get("rank_points")).longValue(),
        ((Number) r.get("recovery_points")).longValue());
    }

    @Transactional
    public Balance change(long customer, int delta, String kind, String orderCode, String couponCode) {
        int points = db.queryForObject("SELECT loyalty_points FROM users WHERE id=? FOR UPDATE", Integer.class,
            customer);
        db.update("INSERT IGNORE INTO loyalty_accounts(customer_id,rank_points,recovery_points) VALUES(?,?,0)",
            customer, points);
        var r = db.queryForMap("SELECT rank_points,recovery_points FROM loyalty_accounts WHERE customer_id=? FOR UPDATE",
            customer);
        Balance old = new Balance(points, ((Number) r.get("rank_points")).longValue(), ((Number) r.get("recovery_points"))
            .longValue());
        Balance next = apply(old, delta, !"REDEEM".equals(kind));
        db.update("UPDATE users SET loyalty_points=? WHERE id=?", next.points(), customer);
        db.update("UPDATE loyalty_accounts SET rank_points=?,recovery_points=? WHERE customer_id=?", next.rank(),
            next.recovery(), customer);
        db.update("INSERT INTO loyalty_point_history(customer_id,delta,balance_after,event_kind,order_code,coupon_code,rank_delta,recovery_after) VALUES(?,?,?,?,?,?,?,?)",
            customer, delta, next.points(), kind, orderCode, couponCode, next.rank() - old.rank(), next.recovery());
        return next;
    }
}
