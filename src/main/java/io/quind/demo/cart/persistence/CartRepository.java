package io.quind.demo.cart.persistence;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quind.demo.cart.domain.Cart;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.UUID;

/** Was a Spring Data {@code JpaRepository}; now a Panache repository. */
@ApplicationScoped
public class CartRepository implements PanacheRepositoryBase<Cart, UUID> {
}
