package io.quind.demo.cart.config;

import io.quind.demo.cart.domain.CartRules;
import io.quind.demo.cart.domain.PricingPolicy;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

import java.time.Clock;

/**
 * Wires the framework-free domain objects. Was a Spring {@code @Configuration} with
 * {@code @Bean} methods. {@code @Singleton} because these types are not proxyable.
 */
public class DomainProducers {

    @Produces
    @Singleton
    PricingPolicy pricingPolicy(CartConfig config) {
        CartConfig.Pricing p = config.pricing();
        return new PricingPolicy(p.taxRate(), p.shippingFee(), p.freeShippingThreshold(), p.currency());
    }

    @Produces
    @Singleton
    CartRules cartRules(CartConfig config) {
        return new CartRules(config.limits().maxQuantityPerItem(), config.limits().maxDistinctItems());
    }

    @Produces
    @Singleton
    Clock clock() {
        return Clock.systemUTC();
    }
}
