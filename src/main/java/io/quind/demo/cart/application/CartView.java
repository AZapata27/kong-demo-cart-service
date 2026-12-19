package io.quind.demo.cart.application;

import io.quind.demo.cart.domain.Cart;
import io.quind.demo.cart.domain.CartItem;
import io.quind.demo.cart.domain.CartStatus;
import io.quind.demo.cart.domain.CartTotals;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read model returned by the API. Part of the public contract shared by v1 and v2. */
public record CartView(
        UUID id,
        String customerId,
        CartStatus status,
        List<Item> items,
        String couponCode,
        CartTotals totals,
        UUID orderId,
        Instant createdAt,
        Instant updatedAt) {

    public record Item(String sku, String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {

        static Item from(CartItem item) {
            return new Item(item.getSku(), item.getName(), item.getUnitPrice(), item.getQuantity(), item.lineTotal());
        }
    }

    public static CartView from(Cart cart, CartTotals totals) {
        return new CartView(
                cart.getId(),
                cart.getCustomerId(),
                cart.getStatus(),
                cart.getItems().stream().map(Item::from).toList(),
                cart.getCouponCode(),
                totals,
                cart.getOrderId(),
                cart.getCreatedAt(),
                cart.getUpdatedAt());
    }
}
