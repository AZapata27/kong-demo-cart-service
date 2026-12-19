package io.quind.demo.cart;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@OpenAPIDefinition(info = @Info(
        title = "Cart Service API",
        version = "1.0",
        description = "Shopping cart: catalog, cart lines, coupons, totals and checkout. "
                + "v1 (Spring Boot) and v2 (Quarkus) must honour this same contract."),
        servers = @Server(url = "/", description = "Same host (direct or behind the gateway)"))
@SpringBootApplication
@ConfigurationPropertiesScan
public class CartServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CartServiceApplication.class, args);
    }
}
