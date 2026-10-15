package vn.edu.iuh.musicstore.service;

import java.math.*;

public final class RefundMath {
    private RefundMath() {}

    public static BigDecimal cumulative(BigDecimal line, BigDecimal subtotal, BigDecimal discount, int purchased,
        int returned) {
        if (purchased <= 0 || returned < 0 || returned > purchased)
            throw new IllegalArgumentException("invalid quantity");
        if (subtotal.signum() == 0)
            return BigDecimal.ZERO;
        return line.multiply(subtotal.subtract(discount)).multiply(BigDecimal.valueOf(returned)).divide(subtotal.multiply(BigDecimal.valueOf(purchased)),
            2, RoundingMode.DOWN);
    }
}
