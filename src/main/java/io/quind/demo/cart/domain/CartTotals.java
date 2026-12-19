package io.quind.demo.cart.domain;

import java.math.BigDecimal;

public record CartTotals(
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal shipping,
        BigDecimal tax,
        BigDecimal total,
        String currency,
        boolean couponApplied) {
}
