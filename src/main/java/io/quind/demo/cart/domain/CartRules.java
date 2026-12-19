package io.quind.demo.cart.domain;

/** Limits that protect the cart from abuse. Plain Java: no framework types in the domain. */
public record CartRules(int maxQuantityPerItem, int maxDistinctItems) {

    public CartRules {
        if (maxQuantityPerItem < 1 || maxDistinctItems < 1) {
            throw new IllegalArgumentException("Cart limits must be positive");
        }
    }
}
