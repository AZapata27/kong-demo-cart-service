package io.quind.demo.cart.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Spring Data repository. In Quarkus this becomes a Panache repository. */
public interface CartRepository extends JpaRepository<Cart, UUID> {
}
