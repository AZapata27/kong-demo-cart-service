package io.quind.demo.cart.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Black-box tests of the HTTP contract. They only use URLs and JSON, so they describe the
 * behaviour the Quarkus version must keep (port them to RestAssured in v2).
 * They need a Postgres: {@code docker compose up -d postgres} (database cart_test).
 */
@SpringBootTest(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/cart_test}"
})
@AutoConfigureMockMvc
@Sql("/reset.sql")
class CartApiTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper json;

    @Test
    void fullShoppingFlow() throws Exception {
        String cartId = createCart("customer-42");

        send(post("/carts/{id}/items", cartId), "{\"sku\":\"KB-001\",\"quantity\":1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.subtotal").value(89.90))
                .andExpect(jsonPath("$.totals.shipping").value(7.99));

        send(post("/carts/{id}/items", cartId), "{\"sku\":\"MS-002\",\"quantity\":1}")
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.totals.subtotal").value(114.40))
                .andExpect(jsonPath("$.totals.shipping").value(0.00));

        send(put("/carts/{id}/coupon", cartId), "{\"code\":\"SAVE10\"}")
                .andExpect(jsonPath("$.totals.discount").value(11.44))
                .andExpect(jsonPath("$.totals.shipping").value(0.00))   // 102.96 >= 100
                .andExpect(jsonPath("$.totals.tax").value(19.56))
                .andExpect(jsonPath("$.totals.total").value(122.52));

        mvc.perform(post("/carts/{id}/checkout", cartId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.orderId").isNotEmpty());

        send(post("/carts/{id}/items", cartId), "{\"sku\":\"KB-001\",\"quantity\":1}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("CART_CLOSED"));
    }

    @Test
    void checkoutReservesStock() throws Exception {
        String first = createCart("a");
        send(post("/carts/{id}/items", first), "{\"sku\":\"MN-005\",\"quantity\":5}").andExpect(status().isOk());
        String second = createCart("b");
        send(post("/carts/{id}/items", second), "{\"sku\":\"MN-005\",\"quantity\":1}").andExpect(status().isOk());

        mvc.perform(post("/carts/{id}/checkout", first)).andExpect(status().isOk());

        mvc.perform(post("/carts/{id}/checkout", second))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"));
    }

    @Test
    void errorsUseProblemDetails() throws Exception {
        mvc.perform(get("/carts/{id}", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.code").value("CART_NOT_FOUND"));

        send(post("/carts"), "{\"customerId\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors.customerId").exists());
    }

    @Test
    void exposesVersionAndHealth() throws Exception {
        mvc.perform(get("/version"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Service-Version", "1.1.0"))
                .andExpect(jsonPath("$.runtime").value(org.hamcrest.Matchers.startsWith("spring-boot/")));

        mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/health/readiness")).andExpect(status().isOk());
        mvc.perform(get("/health/liveness")).andExpect(status().isOk());
    }

    private String createCart(String customerId) throws Exception {
        String body = send(post("/carts"), "{\"customerId\":\"" + customerId + "\"}")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(body);
        return node.get("id").asText();
    }

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String body) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
