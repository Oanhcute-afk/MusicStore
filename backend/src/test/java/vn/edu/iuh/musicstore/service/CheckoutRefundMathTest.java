package vn.edu.iuh.musicstore.service;

import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import vn.edu.iuh.musicstore.dto.CheckoutRequest;
import static org.junit.jupiter.api.Assertions.*;

class CheckoutRefundMathTest {
    private static BigDecimal bd(String x) {
        return new BigDecimal(x);
    }

    private CheckoutRequest request(String price, Map<Long, Integer> qty) {
        return new CheckoutRequest("Customer", "0900000000", "Address", null, "MOMO", null, List.of(1L, 2L),
            "c1d3ac12-5f4e-4b22-b1c8-7895f6a0b113", bd(price), qty);
    }

    @Test
    void samePayloadSameHash() {
        assertEquals(CheckoutIdentity.hash(request("3000000", Map.of(1L, 1, 2L, 2))), CheckoutIdentity.hash(request("3000000.00",
            Map.of(2L, 2, 1L, 1))));
    }

    @Test
    void changedQuantityChangesHash() {
        assertNotEquals(CheckoutIdentity.hash(request("3000000", Map.of(1L, 1))), CheckoutIdentity.hash(request("3000000",
            Map.of(1L, 2))));
    }

    @Test
    void changedPriceChangesHash() {
        assertNotEquals(CheckoutIdentity.hash(request("3000000", Map.of(1L, 1))), CheckoutIdentity.hash(request("3000001",
            Map.of(1L, 1))));
    }

    @Test
    void partialRefundWithCoupon() {
        assertEquals(bd("1800000.00"), RefundMath.cumulative(bd("4000000"), bd("10000000"), bd("1000000"),
            2, 1));
    }

    @Test
    void cumulativeRounding() {
        assertEquals(bd("66.66"), RefundMath.cumulative(bd("100"), bd("100"), bd("0"), 3, 2));
        assertEquals(bd("100.00"), RefundMath.cumulative(bd("100"), bd("100"), bd("0"), 3, 3));
    }

    @Test
    void rejectsExcessQuantity() {
        assertThrows(IllegalArgumentException.class, () -> RefundMath.cumulative(bd("100"), bd("100"), bd("0"),
            1, 2));
    }
}
