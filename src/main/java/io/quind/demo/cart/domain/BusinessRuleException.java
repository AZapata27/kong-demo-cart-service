package io.quind.demo.cart.domain;

/** A request that is well formed but breaks a business rule (HTTP 422). */
public class BusinessRuleException extends DomainException {

    public BusinessRuleException(String code, String message) {
        super(code, message);
    }

    public static BusinessRuleException cartClosed(Object cartId) {
        return new BusinessRuleException("CART_CLOSED", "Cart " + cartId + " is already checked out");
    }

    public static BusinessRuleException insufficientStock(String sku, int requested, int available) {
        return new BusinessRuleException("INSUFFICIENT_STOCK",
                "Requested " + requested + " units of " + sku + " but only " + available + " are available");
    }

    public static BusinessRuleException quantityLimit(String sku, int max) {
        return new BusinessRuleException("QUANTITY_LIMIT_EXCEEDED",
                "A cart can hold at most " + max + " units of " + sku);
    }

    public static BusinessRuleException distinctItemsLimit(int max) {
        return new BusinessRuleException("ITEMS_LIMIT_EXCEEDED",
                "A cart can hold at most " + max + " different products");
    }

    public static BusinessRuleException invalidCoupon(String code) {
        return new BusinessRuleException("INVALID_COUPON", "Coupon " + code + " is not valid");
    }

    public static BusinessRuleException emptyCart(Object cartId) {
        return new BusinessRuleException("EMPTY_CART", "Cart " + cartId + " has no items to check out");
    }
}
