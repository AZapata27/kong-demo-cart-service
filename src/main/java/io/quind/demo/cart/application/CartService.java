package io.quind.demo.cart.application;

import io.quind.demo.cart.domain.Cart;
import io.quind.demo.cart.domain.CartItem;
import io.quind.demo.cart.domain.CartRepository;
import io.quind.demo.cart.domain.CartRules;
import io.quind.demo.cart.domain.NotFoundException;
import io.quind.demo.cart.domain.PricingPolicy;
import io.quind.demo.cart.domain.Product;
import io.quind.demo.cart.domain.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Use cases. Thin on purpose: it loads aggregates, delegates the rules to the domain and
 * maps the result. In Quarkus: {@code @ApplicationScoped} + {@code jakarta.transaction.Transactional}.
 */
@Service
@Transactional
public class CartService {

    private final CartRepository carts;
    private final ProductRepository products;
    private final PricingPolicy pricing;
    private final CartRules rules;
    private final Clock clock;

    public CartService(CartRepository carts, ProductRepository products, PricingPolicy pricing,
                       CartRules rules, Clock clock) {
        this.carts = carts;
        this.products = products;
        this.pricing = pricing;
        this.rules = rules;
        this.clock = clock;
    }

    public CartView create(String customerId) {
        Cart cart = carts.save(new Cart(customerId, now()));
        return view(cart);
    }

    @Transactional(readOnly = true)
    public CartView get(UUID cartId) {
        return view(load(cartId));
    }

    public CartView addItem(UUID cartId, String sku, int quantity) {
        Cart cart = load(cartId);
        cart.addItem(product(sku), quantity, rules, now());
        return view(carts.save(cart));
    }

    public CartView changeQuantity(UUID cartId, String sku, int quantity) {
        Cart cart = load(cartId);
        cart.changeQuantity(product(sku), quantity, rules, now());
        return view(cart);
    }

    public CartView removeItem(UUID cartId, String sku) {
        Cart cart = load(cartId);
        cart.removeItem(sku, now());
        return view(cart);
    }

    public CartView applyCoupon(UUID cartId, String code) {
        Cart cart = load(cartId);
        cart.applyCoupon(code, now());
        return view(cart);
    }

    public CartView removeCoupon(UUID cartId) {
        Cart cart = load(cartId);
        cart.removeCoupon(now());
        return view(cart);
    }

    /**
     * Reserves stock for every line and closes the cart in one transaction. If any line
     * lacks stock, nothing is reserved. Concurrent checkouts are guarded by the
     * {@code @Version} column on Product (optimistic locking).
     */
    public CartView checkout(UUID cartId) {
        Cart cart = load(cartId);
        cart.ensureOpen();
        for (CartItem item : cart.getItems()) {
            product(item.getSku()).reserve(item.getQuantity());
        }
        cart.checkout(now());
        return view(cart);
    }

    @Transactional(readOnly = true)
    public List<Product> catalog() {
        return products.findAllByOrderBySkuAsc();
    }

    private Cart load(UUID cartId) {
        return carts.findById(cartId).orElseThrow(() -> NotFoundException.cart(cartId));
    }

    private Product product(String sku) {
        return products.findById(sku).orElseThrow(() -> NotFoundException.product(sku));
    }

    private CartView view(Cart cart) {
        return CartView.from(cart, pricing.price(cart));
    }

    private Instant now() {
        return clock.instant();
    }
}
