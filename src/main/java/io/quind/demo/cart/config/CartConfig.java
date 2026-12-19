package io.quind.demo.cart.config;

import io.smallrye.config.ConfigMapping;

import java.math.BigDecimal;

/** Typed configuration under {@code cart.*}. Was a Spring {@code @ConfigurationProperties} record. */
@ConfigMapping(prefix = "cart")
public interface CartConfig {

    Pricing pricing();

    Limits limits();

    interface Pricing {
        BigDecimal taxRate();

        BigDecimal shippingFee();

        BigDecimal freeShippingThreshold();

        String currency();
    }

    interface Limits {
        int maxQuantityPerItem();

        int maxDistinctItems();
    }
}
