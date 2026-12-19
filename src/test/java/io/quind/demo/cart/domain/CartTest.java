package io.quind.demo.cart.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CartTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private final CartRules rules = new CartRules(10, 2);
    private final Product keyboard = new Product("KB-001", "Keyboard", new BigDecimal("89.90"), 25);
    private final Product stand = new Product("ST-006", "Stand", new BigDecimal("34.00"), 3);

    @Test
    void addingTheSameProductMergesTheLine() {
        Cart cart = new Cart("c1", NOW);
        cart.addItem(keyboard, 2, rules, NOW);
        cart.addItem(keyboard, 3, rules, NOW);

        assertThat(cart.getItems()).singleElement()
                .satisfies(i -> assertThat(i.getQuantity()).isEqualTo(5));
    }

    @Test
    void rejectsMoreUnitsThanTheLimit() {
        Cart cart = new Cart("c1", NOW);
        cart.addItem(keyboard, 8, rules, NOW);

        assertThatThrownBy(() -> cart.addItem(keyboard, 3, rules, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("QUANTITY_LIMIT_EXCEEDED");
    }

    @Test
    void rejectsMoreUnitsThanInStock() {
        Cart cart = new Cart("c1", NOW);

        assertThatThrownBy(() -> cart.addItem(stand, 4, rules, NOW))
                .extracting("code").isEqualTo("INSUFFICIENT_STOCK");
    }

    @Test
    void rejectsTooManyDistinctProducts() {
        Cart cart = new Cart("c1", NOW);
        cart.addItem(keyboard, 1, rules, NOW);
        cart.addItem(stand, 1, rules, NOW);
        Product third = new Product("CB-004", "Cable", new BigDecimal("9.99"), 100);

        assertThatThrownBy(() -> cart.addItem(third, 1, rules, NOW))
                .extracting("code").isEqualTo("ITEMS_LIMIT_EXCEEDED");
    }

    @Test
    void rejectsUnknownCoupon() {
        Cart cart = new Cart("c1", NOW);

        assertThatThrownBy(() -> cart.applyCoupon("BLACKFRIDAY", NOW))
                .extracting("code").isEqualTo("INVALID_COUPON");
    }

    @Test
    void cannotCheckOutAnEmptyCart() {
        Cart cart = new Cart("c1", NOW);

        assertThatThrownBy(() -> cart.checkout(NOW)).extracting("code").isEqualTo("EMPTY_CART");
    }

    @Test
    void checkedOutCartIsReadOnly() {
        Cart cart = new Cart("c1", NOW);
        cart.addItem(keyboard, 1, rules, NOW);
        cart.checkout(NOW);

        assertThat(cart.getStatus()).isEqualTo(CartStatus.CHECKED_OUT);
        assertThat(cart.getOrderId()).isNotNull();
        assertThatThrownBy(() -> cart.addItem(keyboard, 1, rules, NOW))
                .extracting("code").isEqualTo("CART_CLOSED");
    }
}
