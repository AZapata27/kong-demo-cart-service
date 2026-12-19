package io.quind.demo.cart.api;

import io.quind.demo.cart.application.CartService;
import io.quind.demo.cart.application.CartView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/** HTTP adapter. In Quarkus: a JAX-RS resource ({@code @Path}, {@code @GET}, ...). */
@Tag(name = "Carts")
@RestController
@RequestMapping("/carts")
public class CartController {

    private final CartService service;

    public CartController(CartService service) {
        this.service = service;
    }

    @Operation(summary = "Create an empty cart for a customer")
    @PostMapping
    public ResponseEntity<CartView> create(@Valid @RequestBody ApiRequests.CreateCart request) {
        CartView cart = service.create(request.customerId());
        return ResponseEntity.created(URI.create("/carts/" + cart.id())).body(cart);
    }

    @Operation(summary = "Get a cart with its totals")
    @GetMapping("/{cartId}")
    public CartView get(@PathVariable UUID cartId) {
        return service.get(cartId);
    }

    @Operation(summary = "Add a product, or add more units if it is already in the cart")
    @PostMapping("/{cartId}/items")
    public CartView addItem(@PathVariable UUID cartId, @Valid @RequestBody ApiRequests.AddItem request) {
        return service.addItem(cartId, request.sku(), request.quantity());
    }

    @Operation(summary = "Set the quantity of a product in the cart")
    @PutMapping("/{cartId}/items/{sku}")
    public CartView changeQuantity(@PathVariable UUID cartId, @PathVariable String sku,
                                   @Valid @RequestBody ApiRequests.ChangeQuantity request) {
        return service.changeQuantity(cartId, sku, request.quantity());
    }

    @Operation(summary = "Remove a product from the cart")
    @DeleteMapping("/{cartId}/items/{sku}")
    public CartView removeItem(@PathVariable UUID cartId, @PathVariable String sku) {
        return service.removeItem(cartId, sku);
    }

    @Operation(summary = "Apply a coupon (SAVE10, FLAT5, FREESHIP)")
    @PutMapping("/{cartId}/coupon")
    public CartView applyCoupon(@PathVariable UUID cartId, @Valid @RequestBody ApiRequests.ApplyCoupon request) {
        return service.applyCoupon(cartId, request.code());
    }

    @Operation(summary = "Remove the coupon")
    @DeleteMapping("/{cartId}/coupon")
    public CartView removeCoupon(@PathVariable UUID cartId) {
        return service.removeCoupon(cartId);
    }

    @Operation(summary = "Reserve stock and close the cart")
    @PostMapping("/{cartId}/checkout")
    public CartView checkout(@PathVariable UUID cartId) {
        return service.checkout(cartId);
    }
}
