package io.quind.demo.cart.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;

/**
 * Catalog product with its available stock. Uses only Jakarta Persistence annotations,
 * which Quarkus (Hibernate ORM) understands as-is.
 */
@Entity
@Table(name = "product")
public class Product {

    @Id
    private String sku;

    @Column(nullable = false)
    private String name;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private int stock;

    @Version
    private long version;

    protected Product() {
        // for JPA
    }

    public Product(String sku, String name, BigDecimal unitPrice, int stock) {
        this.sku = sku;
        this.name = name;
        this.unitPrice = unitPrice;
        this.stock = stock;
    }

    public void ensureAvailable(int quantity) {
        if (quantity > stock) {
            throw BusinessRuleException.insufficientStock(sku, quantity, stock);
        }
    }

    /** Takes units out of stock at checkout. */
    public void reserve(int quantity) {
        ensureAvailable(quantity);
        stock -= quantity;
    }

    public String getSku() {
        return sku;
    }

    public String getName() {
        return name;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getStock() {
        return stock;
    }
}
