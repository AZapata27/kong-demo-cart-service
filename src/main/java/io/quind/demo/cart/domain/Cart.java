package io.quind.demo.cart.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Aggregate root. Every rule about what a cart may contain lives here, not in the
 * controller or the service, so the logic moves to Quarkus without changes.
 */
@Entity
@Table(name = "cart")
public class Cart {

    @Id
    private UUID id;

    @Column(name = "customer_id", nullable = false)
    private String customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CartStatus status;

    @Column(name = "coupon_code")
    private String couponCode;

    @Column(name = "order_id")
    private UUID orderId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<CartItem> items = new ArrayList<>();

    protected Cart() {
        // for JPA
    }

    public Cart(String customerId, Instant now) {
        this.id = UUID.randomUUID();
        this.customerId = customerId;
        this.status = CartStatus.OPEN;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void addItem(Product product, int quantity, CartRules rules, Instant now) {
        ensureOpen();
        Optional<CartItem> existing = findItem(product.getSku());
        int newQuantity = existing.map(CartItem::getQuantity).orElse(0) + quantity;
        if (existing.isEmpty() && items.size() >= rules.maxDistinctItems()) {
            throw BusinessRuleException.distinctItemsLimit(rules.maxDistinctItems());
        }
        checkQuantity(product, newQuantity, rules);
        existing.ifPresentOrElse(
                item -> item.setQuantity(newQuantity),
                () -> items.add(new CartItem(this, product, quantity)));
        touch(now);
    }

    public void changeQuantity(Product product, int quantity, CartRules rules, Instant now) {
        ensureOpen();
        CartItem item = findItem(product.getSku()).orElseThrow(() -> NotFoundException.item(product.getSku()));
        checkQuantity(product, quantity, rules);
        item.setQuantity(quantity);
        touch(now);
    }

    public void removeItem(String sku, Instant now) {
        ensureOpen();
        CartItem item = findItem(sku).orElseThrow(() -> NotFoundException.item(sku));
        items.remove(item);
        touch(now);
    }

    public void applyCoupon(String code, Instant now) {
        ensureOpen();
        Coupon coupon = Coupon.fromCode(code).orElseThrow(() -> BusinessRuleException.invalidCoupon(code));
        this.couponCode = coupon.name();
        touch(now);
    }

    public void removeCoupon(Instant now) {
        ensureOpen();
        this.couponCode = null;
        touch(now);
    }

    /**
     * Closes the cart. Stock is reserved by the caller (it owns the products), then this
     * method marks the cart as checked out and records the order id.
     */
    public UUID checkout(Instant now) {
        ensureOpen();
        if (items.isEmpty()) {
            throw BusinessRuleException.emptyCart(id);
        }
        this.status = CartStatus.CHECKED_OUT;
        this.orderId = UUID.randomUUID();
        touch(now);
        return orderId;
    }

    public void ensureOpen() {
        if (status != CartStatus.OPEN) {
            throw BusinessRuleException.cartClosed(id);
        }
    }

    private void checkQuantity(Product product, int quantity, CartRules rules) {
        if (quantity > rules.maxQuantityPerItem()) {
            throw BusinessRuleException.quantityLimit(product.getSku(), rules.maxQuantityPerItem());
        }
        product.ensureAvailable(quantity);
    }

    private Optional<CartItem> findItem(String sku) {
        return items.stream().filter(i -> i.getSku().equals(sku)).findFirst();
    }

    private void touch(Instant now) {
        this.updatedAt = now;
    }

    public Optional<Coupon> coupon() {
        return Coupon.fromCode(couponCode);
    }

    public UUID getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public CartStatus getStatus() {
        return status;
    }

    public String getCouponCode() {
        return couponCode;
    }

    public UUID getOrderId() {
        return orderId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public List<CartItem> getItems() {
        return Collections.unmodifiableList(items);
    }
}
