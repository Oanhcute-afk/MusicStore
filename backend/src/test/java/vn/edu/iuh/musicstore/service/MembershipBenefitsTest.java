package vn.edu.iuh.musicstore.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class MembershipBenefitsTest {
    @Test
    void rankAndBonusPointsAreDeterministic() {
        var program = Map.<String, Object>of("silver_points", 500L, "gold_points", 2000L, "platinum_points", 5000L);
        assertEquals("Bronze", LoyaltyLedger.tier(499, program).name());
        assertEquals(10, LoyaltyLedger.tier(500, program).bonusPercent());
        assertEquals(20, LoyaltyLedger.tier(2000, program).bonusPercent());
        assertEquals(30, LoyaltyLedger.tier(5000, program).bonusPercent());
        assertEquals(12, LoyaltyLedger.points(new BigDecimal("1000000"), new BigDecimal("100000"), 20));
        assertEquals(6, LoyaltyLedger.points(new BigDecimal("500000"), new BigDecimal("100000"), 20));
        assertEquals(10, LoyaltyLedger.points(new BigDecimal("1000000"), new BigDecimal("100000"), null));
    }

    @Test
    void shippingDiscountNeverExceedsFeeOrAppliesToLargeItems() {
        var tier = new LoyaltyLedger.Tier(2, "Gold", 20, BigDecimal.valueOf(10000));
        var quote = new ShippingRules.Quote(BigDecimal.valueOf(5000), "HCM", 1, 2, false, "test");
        assertEquals(BigDecimal.valueOf(5000), LoyaltyLedger.shippingBenefit(tier, quote, true));
        assertEquals(BigDecimal.ZERO, LoyaltyLedger.shippingBenefit(tier, quote, false));
    }
}
