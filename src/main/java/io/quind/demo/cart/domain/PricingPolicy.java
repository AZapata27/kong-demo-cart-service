package io.quind.demo.cart.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Computes the cart totals. Order of operations:
 * <ol>
 *   <li>subtotal = sum of line totals</li>
 *   <li>discount from the coupon, if the cart is eligible (never more than the subtotal)</li>
 *   <li>shipping: free with FREESHIP or when (subtotal - discount) reaches the threshold</li>
 *   <li>tax on (subtotal - discount); shipping is not taxed</li>
 * </ol>
 * Money is rounded HALF_EVEN to 2 decimals.
 */
public class PricingPolicy {

    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_EVEN;

    private final BigDecimal taxRate;
    private final BigDecimal shippingFee;
    private final BigDecimal freeShippingThreshold;
    private final String currency;

    public PricingPolicy(BigDecimal taxRate, BigDecimal shippingFee, BigDecimal freeShippingThreshold, String currency) {
        this.taxRate = taxRate;
        this.shippingFee = shippingFee;
        this.freeShippingThreshold = freeShippingThreshold;
        this.currency = currency;
    }

    public CartTotals price(Cart cart) {
        BigDecimal subtotal = money(cart.getItems().stream()
                .map(CartItem::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        Optional<Coupon> coupon = cart.coupon().filter(c -> c.isEligible(subtotal));
        BigDecimal discount = money(coupon.map(c -> discount(c, subtotal)).orElse(BigDecimal.ZERO));
        BigDecimal taxable = subtotal.subtract(discount);

        boolean freeShipping = cart.getItems().isEmpty()
                || coupon.map(c -> c.kind() == Coupon.Kind.FREE_SHIPPING).orElse(false)
                || taxable.compareTo(freeShippingThreshold) >= 0;
        BigDecimal shipping = money(freeShipping ? BigDecimal.ZERO : shippingFee);

        BigDecimal tax = money(taxable.multiply(taxRate));
        BigDecimal total = money(taxable.add(shipping).add(tax));

        return new CartTotals(subtotal, discount, shipping, tax, total, currency, coupon.isPresent());
    }

    private static BigDecimal discount(Coupon coupon, BigDecimal subtotal) {
        return switch (coupon.kind()) {
            case PERCENTAGE -> subtotal.multiply(coupon.value());
            case FIXED_AMOUNT -> coupon.value().min(subtotal);
            case FREE_SHIPPING -> BigDecimal.ZERO;
        };
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(SCALE, ROUNDING);
    }
}
