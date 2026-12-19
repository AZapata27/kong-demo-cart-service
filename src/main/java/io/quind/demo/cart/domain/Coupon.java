package io.quind.demo.cart.domain;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Coupons supported by the store. Kept as an enum on purpose: the demo focuses on the
 * migration, not on a promotions engine.
 */
public enum Coupon {

    /** 10% off the subtotal. */
    SAVE10(Kind.PERCENTAGE, new BigDecimal("0.10"), BigDecimal.ZERO),
    /** 5.00 off when the subtotal is at least 50.00. */
    FLAT5(Kind.FIXED_AMOUNT, new BigDecimal("5.00"), new BigDecimal("50.00")),
    /** Free shipping, no minimum. */
    FREESHIP(Kind.FREE_SHIPPING, BigDecimal.ZERO, BigDecimal.ZERO);

    public enum Kind { PERCENTAGE, FIXED_AMOUNT, FREE_SHIPPING }

    private final Kind kind;
    private final BigDecimal value;
    private final BigDecimal minimumSubtotal;

    Coupon(Kind kind, BigDecimal value, BigDecimal minimumSubtotal) {
        this.kind = kind;
        this.value = value;
        this.minimumSubtotal = minimumSubtotal;
    }

    public static Optional<Coupon> fromCode(String code) {
        if (code == null) {
            return Optional.empty();
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values()).filter(c -> c.name().equals(normalized)).findFirst();
    }

    public Kind kind() {
        return kind;
    }

    public BigDecimal value() {
        return value;
    }

    public boolean isEligible(BigDecimal subtotal) {
        return subtotal.compareTo(minimumSubtotal) >= 0;
    }
}
