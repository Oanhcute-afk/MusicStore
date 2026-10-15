package vn.edu.iuh.musicstore.ai;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class AiPriceConstraintTest {
    @Test
    void trenBayTrieuIsStrictLowerBound() {
        var filter = AiPriceConstraint.parse("Tìm nhạc cụ trên 7 triệu đồng");
        assertTrue(filter.specified());
        assertTrue(filter.matches(new BigDecimal("7900000")));
        assertFalse(filter.matches(new BigDecimal("7000000")));
        assertFalse(filter.matches(new BigDecimal("6460000")));
    }

    @Test
    void duoiBaTrieuIsStrictUpperBound() {
        var filter = AiPriceConstraint.parse("Tìm nhạc cụ dưới 3 triệu");
        assertTrue(filter.matches(new BigDecimal("2999000")));
        assertFalse(filter.matches(new BigDecimal("3000000")));
    }

    @Test
    void tuBayDenMuoiHaiTrieuInclusive() {
        var filter = AiPriceConstraint.parse("Nhạc cụ từ 7 đến 12 triệu");
        assertTrue(filter.matches(new BigDecimal("7000000")));
        assertTrue(filter.matches(new BigDecimal("12000000")));
        assertFalse(filter.matches(new BigDecimal("12510000")));
    }

    @Test
    void formattedVndNumberRecognized() {
        var filter = AiPriceConstraint.parse("Sản phẩm trên 7.000.000đ");
        assertFalse(filter.matches(new BigDecimal("7000000")));
        assertTrue(filter.matches(new BigDecimal("7900000")));
    }

    @Test
    void noPriceDoesNotRejectProducts() {
        var filter = AiPriceConstraint.parse("Tư vấn nhạc cụ cho người mới");
        assertFalse(filter.specified());
        assertTrue(filter.matches(new BigDecimal("1000000")));
    }

    @Test
    void modelSuffixIsNotABudget() {
        assertFalse(AiPriceConstraint.parse("Tôi đang xem Grand Piano Yamaha GB1K").specified());
        assertFalse(AiPriceConstraint.parse("Tư vấn Yamaha F310").specified());
        assertEquals(0, new BigDecimal("15000000").compareTo(AiPriceConstraint.parse("GB1K, ngân sách 15 triệu").max()));
        assertEquals(0, new BigDecimal("1000").compareTo(AiPriceConstraint.parse("dưới 1k").max()));
    }
}
