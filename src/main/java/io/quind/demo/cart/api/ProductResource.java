package io.quind.demo.cart.api;

import io.quind.demo.cart.application.CartService;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Products")
@Path("/products")
@Produces(MediaType.APPLICATION_JSON)
public class ProductResource {

    public record ProductView(String sku, String name, BigDecimal unitPrice, int stock) {
    }

    private final CartService service;

    public ProductResource(CartService service) {
        this.service = service;
    }

    @Operation(summary = "List the catalog with current stock")
    @GET
    public List<ProductView> list() {
        return service.catalog().stream()
                .map(p -> new ProductView(p.getSku(), p.getName(), p.getUnitPrice(), p.getStock()))
                .toList();
    }
}
