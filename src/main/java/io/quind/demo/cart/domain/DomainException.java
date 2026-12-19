package io.quind.demo.cart.domain;

/**
 * Base type for business rule violations. The {@code code} is part of the public API
 * contract (it is returned in the error body), so keep it stable across implementations.
 */
public abstract class DomainException extends RuntimeException {

    private final String code;

    protected DomainException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String code() {
        return code;
    }
}
