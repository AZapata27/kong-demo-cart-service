package io.quind.demo.cart.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class PricingPolicyTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private final PricingPolicy pricing =
            new PricingPolicy(new BigDecimal("0.19"), new BigDecimal("7.99"), new BigDecimal("100.00"), "USD");
    private final CartRules rules = new CartRules(10, 20);

    private Cart cartWith(String price, int quantity) {
        Cart cart = new Cart("customer-1", NOW);
        cart.addItem(new Product("SKU-1", "Item", new BigDecimal(price), 100), quantity, rules, NOW);
        return cart;
    }

    @Test
    void emptyCartCostsNothing() {
        CartTotals totals = pricing.price(new Cart("customer-1", NOW));
        assertThat(totals.total()).isEqualByComparingTo("0.00");
        assertThat(totals.shipping()).isEqualByComparingTo("0.00");
    }

    @Test
    void chargesShippingBelowThresholdAndTaxesOnlyGoods() {
        CartTotals totals = pricing.price(cartWith("24.50", 2)); // 49.00

        assertThat(totals.subtotal()).isEqualByComparingTo("49.00");
        assertThat(totals.shipping()).isEqualByComparingTo("7.99");
        assertThat(totals.tax()).isEqualByComparingTo("9.31");    // 49.00 * 0.19 = 9.31
        assertThat(totals.total()).isEqualByComparingTo("66.30");
    }

    @Test
    void freeShippingFromThreshold() {
        CartTotals totals = pricing.price(cartWith("50.00", 2));
        assertThat(totals.shipping()).isEqualByComparingTo("0.00");
        assertThat(totals.total()).isEqualByComparingTo("119.00");
    }

    @Test
    void percentageCouponCanDropCartBelowFreeShipping() {
        Cart cart = cartWith("50.00", 2);                         // 100.00
        cart.applyCoupon("save10", NOW);

        CartTotals totals = pricing.price(cart);

        assertThat(totals.couponApplied()).isTrue();
        assertThat(totals.discount()).isEqualByComparingTo("10.00");
        assertThat(totals.shipping()).isEqualByComparingTo("7.99"); // 90.00 < 100.00
        assertThat(totals.tax()).isEqualByComparingTo("17.10");
        assertThat(totals.total()).isEqualByComparingTo("115.09");
    }

    @Test
    void fixedCouponRequiresMinimumSubtotal() {
        Cart cart = cartWith("24.50", 2);                         // 49.00 < 50.00
        cart.applyCoupon("FLAT5", NOW);

        CartTotals totals = pricing.price(cart);

        assertThat(totals.couponApplied()).isFalse();
        assertThat(totals.discount()).isEqualByComparingTo("0.00");
    }

    @Test
    void freeShippingCoupon() {
        Cart cart = cartWith("9.99", 1);
        cart.applyCoupon("FREESHIP", NOW);

        CartTotals totals = pricing.price(cart);

        assertThat(totals.shipping()).isEqualByComparingTo("0.00");
        assertThat(totals.total()).isEqualByComparingTo("11.89");  // 9.99 + 1.90
    }
}
