package io.quind.demo.cart.api;

import io.quind.demo.cart.application.CartService;
import io.quind.demo.cart.application.CartView;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.net.URI;
import java.util.UUID;

/**
 * HTTP adapter. Was a Spring {@code @RestController}; now a Quarkus REST (JAX-RS) resource.
 * {@code @Consumes} goes only on methods with a body: at class level, a body-less
 * {@code POST /checkout} without Content-Type would get 415, which v1 does not do.
 */
@Tag(name = "Carts")
@Path("/carts")
@Produces(MediaType.APPLICATION_JSON)
public class CartResource {

    private final CartService service;

    public CartResource(CartService service) {
        this.service = service;
    }

    @Operation(summary = "Create an empty cart for a customer")
    @Consumes(MediaType.APPLICATION_JSON)
    @POST
    public Response create(@Valid ApiRequests.CreateCart request) {
        CartView cart = service.create(request.customerId());
        return Response.created(URI.create("/carts/" + cart.id())).entity(cart).build();
    }

    @Operation(summary = "Get a cart with its totals")
    @GET
    @Path("/{cartId}")
    public CartView get(@PathParam("cartId") UUID cartId) {
        return service.get(cartId);
    }

    @Operation(summary = "Add a product, or add more units if it is already in the cart")
    @Consumes(MediaType.APPLICATION_JSON)
    @POST
    @Path("/{cartId}/items")
    public CartView addItem(@PathParam("cartId") UUID cartId, @Valid ApiRequests.AddItem request) {
        return service.addItem(cartId, request.sku(), request.quantity());
    }

    @Operation(summary = "Set the quantity of a product in the cart")
    @Consumes(MediaType.APPLICATION_JSON)
    @PUT
    @Path("/{cartId}/items/{sku}")
    public CartView changeQuantity(@PathParam("cartId") UUID cartId, @PathParam("sku") String sku,
                                   @Valid ApiRequests.ChangeQuantity request) {
        return service.changeQuantity(cartId, sku, request.quantity());
    }

    @Operation(summary = "Remove a product from the cart")
    @DELETE
    @Path("/{cartId}/items/{sku}")
    public CartView removeItem(@PathParam("cartId") UUID cartId, @PathParam("sku") String sku) {
        return service.removeItem(cartId, sku);
    }

    @Operation(summary = "Apply a coupon (SAVE10, FLAT5, FREESHIP)")
    @Consumes(MediaType.APPLICATION_JSON)
    @PUT
    @Path("/{cartId}/coupon")
    public CartView applyCoupon(@PathParam("cartId") UUID cartId, @Valid ApiRequests.ApplyCoupon request) {
        return service.applyCoupon(cartId, request.code());
    }

    @Operation(summary = "Remove the coupon")
    @DELETE
    @Path("/{cartId}/coupon")
    public CartView removeCoupon(@PathParam("cartId") UUID cartId) {
        return service.removeCoupon(cartId);
    }

    @Operation(summary = "Reserve stock and close the cart")
    @POST
    @Path("/{cartId}/checkout")
    public CartView checkout(@PathParam("cartId") UUID cartId) {
        return service.checkout(cartId);
    }
}
