package io.quind.demo.cart.domain;

public class NotFoundException extends DomainException {

    public NotFoundException(String code, String message) {
        super(code, message);
    }

    public static NotFoundException cart(Object id) {
        return new NotFoundException("CART_NOT_FOUND", "Cart " + id + " does not exist");
    }

    public static NotFoundException product(String sku) {
        return new NotFoundException("PRODUCT_NOT_FOUND", "Product " + sku + " does not exist");
    }

    public static NotFoundException item(String sku) {
        return new NotFoundException("ITEM_NOT_IN_CART", "Product " + sku + " is not in the cart");
    }
}
