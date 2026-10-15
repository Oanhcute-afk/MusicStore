package vn.edu.iuh.musicstore.controller;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import vn.edu.iuh.musicstore.service.*;
import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ShippingController {
    private final JdbcTemplate db;
    public ShippingController(JdbcTemplate db) {
        this.db = db;
    }

    @GetMapping("/catalog/shipping-provinces")
    public Object provinces() {
        return ShippingRules.PROVINCES;
    }

    @GetMapping("/admin/shipping-rates")
    public Object rates() {
        return db.queryForList("SELECT * FROM shipping_rates ORDER BY region");
    }

    public record Rate(BigDecimal regularFee, BigDecimal freeThreshold, BigDecimal bulkyFee, Integer minDays,
        Integer maxDays, Integer bulkyExtraDays, BigDecimal largeFee, Integer largeExtraDays, BigDecimal specialFee,
        Integer specialExtraDays) {}

    @PutMapping("/admin/shipping-rates/{region}")
    public void save(@PathVariable String region, @RequestBody Rate r) {
        if (!Set.of("HCM", "SOUTH", "OTHER").contains(region) || r == null || r.regularFee() == null || r.freeThreshold() == null
            || r.bulkyFee() == null || r.minDays() == null || r.maxDays() == null || r.bulkyExtraDays() == null
            || r.regularFee().signum() < 0 || r.freeThreshold().signum() < 0 || r.bulkyFee().signum() <= 0
            || r.regularFee().compareTo(new BigDecimal("100000000")) > 0 || r.freeThreshold().compareTo(new BigDecimal("1000000000")) > 0
            || r.bulkyFee().compareTo(new BigDecimal("100000000")) > 0 || r.minDays() < 1 || r.maxDays() < r.minDays()
            || r.maxDays() > 60 || r.bulkyExtraDays() < 0 || r.bulkyExtraDays() > 60)
            throw ErrorUtil.bad("Phí hoặc thời gian giao không hợp lệ");
        if (!optionalFee(r.largeFee()) || !optionalFee(r.specialFee()) || !optionalDays(r.largeExtraDays())
            || !optionalDays(r.specialExtraDays()))
            throw ErrorUtil.bad("Phụ phí hoặc ngày tăng thêm không hợp lệ");
        db.update("UPDATE shipping_rates SET regular_fee=?,free_threshold=?,bulky_fee=?,min_days=?,max_days=?,bulky_extra_days=?,large_fee=COALESCE(?,large_fee),large_extra_days=COALESCE(?,large_extra_days),special_fee=COALESCE(?,special_fee),special_extra_days=COALESCE(?,special_extra_days) WHERE region=?",
            r.regularFee(), r.freeThreshold(), r.bulkyFee(), r.minDays(), r.maxDays(), r.bulkyExtraDays(),
            r.largeFee(), r.largeExtraDays(), r.specialFee(), r.specialExtraDays(), region);
    }

    private boolean optionalFee(BigDecimal v) {
        return v == null || v.signum() >= 0 && v.compareTo(new BigDecimal("100000000")) <= 0 && v.scale() <= 2;
    }

    private boolean optionalDays(Integer v) {
        return v == null || v >= 0 && v <= 60;
    }
}
