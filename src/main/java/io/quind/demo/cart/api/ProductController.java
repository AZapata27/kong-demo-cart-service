package io.quind.demo.cart.api;

import io.quind.demo.cart.application.CartService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "Products")
@RestController
public class ProductController {

    public record ProductView(String sku, String name, BigDecimal unitPrice, int stock) {
    }

    private final CartService service;

    public ProductController(CartService service) {
        this.service = service;
    }

    @Operation(summary = "List the catalog with current stock")
    @GetMapping("/products")
    public List<ProductView> list() {
        return service.catalog().stream()
                .map(p -> new ProductView(p.getSku(), p.getName(), p.getUnitPrice(), p.getStock()))
                .toList();
    }
}
