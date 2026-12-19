package io.quind.demo.cart.config;

import io.quind.demo.cart.domain.CartRules;
import io.quind.demo.cart.domain.PricingPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/** Wires the framework-free domain objects. In Quarkus: a CDI producer class. */
@Configuration
public class DomainConfig {

    @Bean
    PricingPolicy pricingPolicy(CartProperties properties) {
        CartProperties.Pricing p = properties.pricing();
        return new PricingPolicy(p.taxRate(), p.shippingFee(), p.freeShippingThreshold(), p.currency());
    }

    @Bean
    CartRules cartRules(CartProperties properties) {
        return new CartRules(properties.limits().maxQuantityPerItem(), properties.limits().maxDistinctItems());
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
