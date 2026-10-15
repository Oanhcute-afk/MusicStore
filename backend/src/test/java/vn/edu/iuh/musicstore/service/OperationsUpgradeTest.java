package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.util.*;
import vn.edu.iuh.musicstore.model.Product;

class OperationsUpgradeTest {
    @Test
    void refundAfterRedemptionCreatesDebtAndNextOrderPaysIt() {
        var initial = new LoyaltyLedger.Balance(0, 0, 0);
        var earned = LoyaltyLedger.apply(initial, 500, true);
        var redeemed = LoyaltyLedger.apply(earned, - 250, false);
        assertEquals(new LoyaltyLedger.Balance(250, 500, 0), redeemed);
        var refunded = LoyaltyLedger.apply(redeemed, - 500, true);
        assertEquals(new LoyaltyLedger.Balance(0, 0, 250), refunded);
        var next = LoyaltyLedger.apply(refunded, 150, true);
        assertEquals(new LoyaltyLedger.Balance(0, 150, 100), next);
        assertEquals(new LoyaltyLedger.Balance(100, 350, 0), LoyaltyLedger.apply(next, 200, true));
    }

    @Test
    void cannotRedeemWithoutBalance() {
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> LoyaltyLedger.apply(new LoyaltyLedger.Balance(5,
            100, 0), - 10, false));
    }

    @Test
    void partialRefundUsesCumulativeRoundingAndOriginalRate() {
        var rate = new BigDecimal("100000");
        assertEquals(1, LoyaltyLedger.points(new BigDecimal("250000"), rate) - LoyaltyLedger.points(new BigDecimal("190000"),
            rate));
        assertEquals(2, LoyaltyLedger.points(new BigDecimal("250000"), rate));
    }

    private Product product(String group) {
        var p = new Product();
        p.setShippingGroup(group);
        return p;
    }

    private Map<String, Object> rates() {
        return Map.of("regular_fee", new BigDecimal("30000"), "free_threshold", new BigDecimal("2000000"),
            "bulky_fee", new BigDecimal("500000"), "min_days", 1, "max_days", 2, "bulky_extra_days", 2, "large_fee",
            new BigDecimal("50000"), "large_extra_days", 1, "special_fee", new BigDecimal("800000"), "special_extra_days",
            4);
    }

    @Test
    void mixedCartChargesEverySpecialItemAndLongestEta() {
        var q = ShippingRules.calculate("HCM", new BigDecimal("1000000"), List.of(new ShippingRules.Line(product("SMALL"),
            1), new ShippingRules.Line(product("LARGE"), 1), new ShippingRules.Line(product("BULKY"), 2), new ShippingRules.Line(product("SPECIAL"),
            1)), rates());
        assertEquals(new BigDecimal("1880000"), q.fee());
        assertEquals(5, q.minDays());
        assertEquals(6, q.maxDays());
        assertTrue(q.policy().contains("BULKY=2"));
    }

    @Test
    void thresholdWaivesOnlyBaseFee() {
        var q = ShippingRules.calculate("HCM", new BigDecimal("2000000"), List.of(new ShippingRules.Line(product("REGULAR"),
            1), new ShippingRules.Line(product("BULKY"), 1)), rates());
        assertEquals(new BigDecimal("500000"), q.fee());
        assertEquals(4, q.maxDays());
    }

    @Test
    void manualGroupOverridesName() {
        var p = product("REGULAR");
        p.setName("Grand Piano");
        assertEquals("REGULAR", ShippingRules.group(p));
    }
}
