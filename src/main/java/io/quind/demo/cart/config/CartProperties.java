package io.quind.demo.cart.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

/** Typed configuration under the {@code cart.*} prefix. In Quarkus: {@code @ConfigMapping}. */
@Validated
@ConfigurationProperties(prefix = "cart")
public record CartProperties(@Valid @NotNull Pricing pricing, @Valid @NotNull Limits limits) {

    public record Pricing(
            @NotNull @DecimalMin("0.0") BigDecimal taxRate,
            @NotNull @DecimalMin("0.0") BigDecimal shippingFee,
            @NotNull @DecimalMin("0.0") BigDecimal freeShippingThreshold,
            @NotBlank String currency) {
    }

    public record Limits(@Min(1) int maxQuantityPerItem, @Min(1) int maxDistinctItems) {
    }
}
