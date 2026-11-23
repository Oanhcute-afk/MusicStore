package vn.edu.iuh.musicstore.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.iuh.musicstore.model.Coupon;
import vn.edu.iuh.musicstore.repository.CouponRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/** Customer's bill-wide coupon wallet; distinct from per-product promotions. */
@Service
public class CouponWalletService {
    private final JdbcTemplate jdbc;
    private final CouponRepository coupons;
    private final CurrentUser current;
    public CouponWalletService(JdbcTemplate jdbc, CouponRepository coupons, CurrentUser current) {
        this.jdbc = jdbc;
        this.coupons = coupons;
        this.current = current;
    }

    private boolean active(Coupon c) {
        LocalDateTime now = LocalDateTime.now();
        return Boolean.TRUE.equals(c.getIsActive()) && c.getStartAt() != null && c.getEndAt() != null
                && !now.isBefore(c.getStartAt()) && !now.isAfter(c.getEndAt());
    }

    public static BigDecimal discount(Coupon c, BigDecimal subtotal) {
        BigDecimal value = "PERCENT".equals(c.getDiscountType())
                ? subtotal.multiply(c.getDiscountValue()).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                : c.getDiscountValue();
        if (c.getMaxDiscount() != null)
            value = value.min(c.getMaxDiscount());
        return value.max(BigDecimal.ZERO).min(subtotal);
    }

    private long usedGlobally(Long couponId) {
        Long used = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE coupon_id=? AND (status <> 'CANCELLED' OR completed_at IS NOT NULL)",
                Long.class, couponId);
        return used == null ? 0 : used;
    }

    private long usedByCustomer(Long customerId, Long couponId) {
        Long used = jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE customer_id=? AND coupon_id=? AND (status <> 'CANCELLED' OR completed_at IS NOT NULL)",
                Long.class, customerId, couponId);
        return used == null ? 0 : used;
    }

    public boolean owned(Long customerId, Long couponId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM customer_coupons WHERE customer_id=? AND coupon_id=?",
                Integer.class, customerId, couponId);
        return count != null && count > 0;
    }

    private void customer() {
        if (!"CUSTOMER".equals(current.get().getRole()))
            throw ErrorUtil.forbidden();
    }

    private Map<String, Object> display(Coupon c, Long userId) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("code", c.getCode());
        m.put("description", c.getDescription());
        m.put("discountType", c.getDiscountType());
        m.put("discountValue", c.getDiscountValue());
        m.put("maxDiscount", c.getMaxDiscount());
        m.put("minOrderAmount", c.getMinOrderAmount());
        m.put("endAt", c.getEndAt());
        m.put("owned", owned(userId, c.getId()));
        m.put("used", usedByCustomer(userId, c.getId()) > 0);
        m.put("exhausted", c.getUsageLimit() != null && usedGlobally(c.getId()) >= c.getUsageLimit());
        return m;
    }

    private boolean rewardOnly(Long couponId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM loyalty_rewards WHERE coupon_id=?", Integer.class,
                couponId) > 0;
    }

    public List<Map<String, Object>> available() {
        customer();
        Long id = current.get().getId();
        return coupons.findAll().stream().filter(this::active).filter(c -> !rewardOnly(c.getId())).map(c -> display(c,
                id)).toList();
    }

    public List<Map<String, Object>> mine() {
        customer();
        Long id = current.get().getId();
        return coupons.findAll().stream().filter(c -> owned(id, c.getId())).map(c -> display(c, id)).toList();
    }

    @Transactional
    public Map<String, Object> claim(String rawCode) {
        customer();
        if (rawCode == null || rawCode.isBlank())
            throw ErrorUtil.bad("Vui lòng nhập mã giảm giá");
        Coupon c = coupons.findByCodeIgnoreCase(rawCode.trim())
                .orElseThrow(() -> ErrorUtil.bad("Mã giảm giá không tồn tại"));
        if (rewardOnly(c.getId()))
            throw ErrorUtil.bad("Mã này chỉ nhận bằng cách đổi điểm khách hàng thân thiết");
        if (!active(c))
            throw ErrorUtil.bad("Mã giảm giá không còn hiệu lực");
        if (c.getUsageLimit() != null && usedGlobally(c.getId()) >= c.getUsageLimit())
            throw ErrorUtil.bad("Mã đã hết lượt sử dụng");
        Long id = current.get().getId();
        if (owned(id, c.getId()))
            throw ErrorUtil.bad("Bạn đã lưu mã giảm giá này rồi");
        jdbc.update("INSERT INTO customer_coupons(customer_id,coupon_id,claimed_at) VALUES(?,?,NOW(6))", id,
                c.getId());
        return display(c, id);
    }

    public Coupon validateOwned(String raw, BigDecimal subtotal, Long userId) {
        if (raw == null || raw.isBlank())
            return null;
        String code = raw.trim();
        Coupon c = coupons.findByCodeIgnoreCase(code)
                .orElseThrow(() -> ErrorUtil.bad("Mã giảm giá không tồn tại"));
        if (!owned(userId, c.getId()))
            throw ErrorUtil.bad("Bạn chưa lưu mã này vào ví ưu đãi");
        if (!active(c))
            throw ErrorUtil.bad("Mã đã hết hạn hoặc bị khóa");
        if (subtotal.compareTo(c.getMinOrderAmount()) < 0)
            throw ErrorUtil.bad("Đơn cần thêm " + c.getMinOrderAmount().subtract(subtotal).stripTrailingZeros().toPlainString()
                    + " đ sau khuyến mãi để dùng mã");
        if (usedByCustomer(userId, c.getId()) > 0)
            throw ErrorUtil.bad("Mã này đã sử dụng cho đơn khác");
        if (c.getUsageLimit() != null && usedGlobally(c.getId()) >= c.getUsageLimit())
            throw ErrorUtil.bad("Mã đã hết số lượt sử dụng");
        return c;
    }
    /** Lock the customer's wallet row within the order transaction to prevent using one coupon twice concurrently. */
    public Coupon validateOwnedForCheckout(String raw, BigDecimal subtotal, Long userId) {
        if (raw == null || raw.isBlank())
            return null;
        Coupon preliminary = validateOwned(raw, subtotal, userId);
        // SELECT FOR UPDATE is held until OrderService.checkout transaction commits.
        jdbc.queryForObject("SELECT id FROM customer_coupons WHERE customer_id=? AND coupon_id=? FOR UPDATE",
                Long.class, userId, preliminary.getId());
        jdbc.queryForObject("SELECT id FROM coupons WHERE id=? FOR UPDATE", Long.class, preliminary.getId());
        // Locking reads use current committed rows even under MariaDB REPEATABLE READ.
        var used = jdbc.queryForList("SELECT customer_id FROM orders WHERE coupon_id=? AND (status <> 'CANCELLED' OR completed_at IS NOT NULL) FOR UPDATE",
                Long.class, preliminary.getId());
        if (used.contains(userId))
            throw ErrorUtil.bad("Mã này đã sử dụng cho đơn khác");
        if (preliminary.getUsageLimit() != null && used.size() >= preliminary.getUsageLimit())
            throw ErrorUtil.bad("Mã đã hết số lượt sử dụng");
        return preliminary;
    }

    public Object checkoutOptions(BigDecimal subtotal) {
        if (subtotal == null || subtotal.signum() < 0) throw ErrorUtil.bad("Giá trị hóa đơn không hợp lệ");
        customer();
        Long id = current.get().getId();
        return coupons.findAll().stream().filter(c -> owned(id, c.getId())).map(c -> {
            Map<String, Object> row = display(c, id);
            try {
                validateOwned(c.getCode(), subtotal, id);
                row.put("eligible", true);
                row.put("estimatedDiscount", discount(c, subtotal));
            } catch (org.springframework.web.server.ResponseStatusException ex) {
                row.put("eligible", false);
                row.put("reason", ex.getReason());
                row.put("estimatedDiscount", BigDecimal.ZERO);
            }
            return row;
        }).toList();
    }

    public Object best(BigDecimal subtotal) {
        if (subtotal == null || subtotal.signum() < 0)
            throw ErrorUtil.bad("Giá trị hóa đơn không hợp lệ");
        customer();
        Long id = current.get().getId();
        return coupons.findAll().stream().filter(this::active).filter(c -> owned(id, c.getId()))
                .filter(c -> usedByCustomer(id, c.getId()) == 0)
                .filter(c -> subtotal.compareTo(c.getMinOrderAmount()) >= 0)
                .filter(c -> c.getUsageLimit() == null || usedGlobally(c.getId()) < c.getUsageLimit())
                .max(Comparator.comparing(c -> discount(c, subtotal)))
                .map(c -> (Object) Map.of("code", c.getCode(), "discount", discount(c, subtotal)))
                .orElse(Map.of("code", "", "discount", BigDecimal.ZERO));
    }
}
