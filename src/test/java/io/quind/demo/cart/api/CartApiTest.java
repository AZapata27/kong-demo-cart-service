package io.quind.demo.cart.api;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import jakarta.inject.Inject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.startsWith;

/**
 * Black-box tests of the HTTP contract, ported one-to-one from v1 (MockMvc → RestAssured).
 * Same scenarios, same URLs, same expected JSON. They need a Postgres:
 * {@code docker compose up -d postgres} (database cart_test).
 */
@QuarkusTest
class CartApiTest {

    @Inject
    DataSource dataSource;

    /** Was Spring's {@code @Sql("/reset.sql")}. */
    @BeforeEach
    void resetDatabase() throws Exception {
        TestDatabase.run(dataSource, "/reset.sql");
    }

    @Test
    void fullShoppingFlow() {
        String cartId = createCart("customer-42");

        post("/carts/" + cartId + "/items", "{\"sku\":\"KB-001\",\"quantity\":1}")
                .statusCode(200)
                .body("totals.subtotal", equalTo(89.90f))
                .body("totals.shipping", equalTo(7.99f));

        post("/carts/" + cartId + "/items", "{\"sku\":\"MS-002\",\"quantity\":1}")
                .body("items.size()", equalTo(2))
                .body("totals.subtotal", equalTo(114.40f))
                .body("totals.shipping", equalTo(0.00f));

        put("/carts/" + cartId + "/coupon", "{\"code\":\"SAVE10\"}")
                .body("totals.discount", equalTo(11.44f))
                .body("totals.shipping", equalTo(0.00f))     // 102.96 >= 100
                .body("totals.tax", equalTo(19.56f))
                .body("totals.total", equalTo(122.52f));

        given().when().post("/carts/" + cartId + "/checkout").then()
                .statusCode(200)
                .body("status", equalTo("CHECKED_OUT"))
                .body("orderId", notNullValue());

        post("/carts/" + cartId + "/items", "{\"sku\":\"KB-001\",\"quantity\":1}")
                .statusCode(422)
                .body("code", equalTo("CART_CLOSED"));
    }

    @Test
    void checkoutReservesStock() {
        String first = createCart("a");
        post("/carts/" + first + "/items", "{\"sku\":\"MN-005\",\"quantity\":5}").statusCode(200);
        String second = createCart("b");
        post("/carts/" + second + "/items", "{\"sku\":\"MN-005\",\"quantity\":1}").statusCode(200);

        given().when().post("/carts/" + first + "/checkout").then().statusCode(200);

        given().when().post("/carts/" + second + "/checkout").then()
                .statusCode(422)
                .body("code", equalTo("INSUFFICIENT_STOCK"));
    }

    @Test
    void errorsUseProblemDetails() {
        given().when().get("/carts/00000000-0000-0000-0000-000000000000").then()
                .statusCode(404)
                .contentType("application/problem+json")
                .body("code", equalTo("CART_NOT_FOUND"));

        post("/carts", "{\"customerId\":\"\"}")
                .statusCode(400)
                .body("code", equalTo("VALIDATION_ERROR"))
                .body("errors.customerId", notNullValue());
    }

    @Test
    void exposesVersionAndHealth() {
        given().when().get("/version").then()
                .statusCode(200)
                .header("X-Service-Version", "2.0.0")
                .body("runtime", startsWith("quarkus/"));

        given().when().get("/health").then().statusCode(200).body("status", equalTo("UP"));
        given().when().get("/health/readiness").then().statusCode(200);
        given().when().get("/health/liveness").then().statusCode(200);
    }

    private String createCart(String customerId) {
        return post("/carts", "{\"customerId\":\"" + customerId + "\"}")
                .statusCode(201)
                .header("Location", notNullValue())
                .extract().path("id");
    }

    private static ValidatableResponse post(String path, String body) {
        return given().contentType(ContentType.JSON).body(body).when().post(path).then();
    }

    private static ValidatableResponse put(String path, String body) {
        return given().contentType(ContentType.JSON).body(body).when().put(path).then();
    }
}
