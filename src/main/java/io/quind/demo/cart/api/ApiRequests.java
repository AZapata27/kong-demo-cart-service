package io.quind.demo.cart.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request bodies. Jakarta Bean Validation works the same in Quarkus (Hibernate Validator). */
public final class ApiRequests {

    private ApiRequests() {
    }

    public record CreateCart(@NotBlank @Size(max = 64) String customerId) {
    }

    public record AddItem(@NotBlank String sku, @Min(1) @Max(1000) int quantity) {
    }

    public record ChangeQuantity(@Min(1) @Max(1000) int quantity) {
    }

    public record ApplyCoupon(@NotBlank @Size(max = 32) String code) {
    }
}
