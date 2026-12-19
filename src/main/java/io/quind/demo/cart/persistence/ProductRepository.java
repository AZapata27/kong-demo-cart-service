package io.quind.demo.cart.persistence;

import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import io.quarkus.panache.common.Sort;
import io.quind.demo.cart.domain.Product;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class ProductRepository implements PanacheRepositoryBase<Product, String> {

    /** Was the derived query {@code findAllByOrderBySkuAsc()}. */
    public List<Product> listOrderedBySku() {
        return listAll(Sort.by("sku"));
    }
}
