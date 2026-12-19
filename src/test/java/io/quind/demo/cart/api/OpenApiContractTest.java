package io.quind.demo.cart.api;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Drift check: every path and method in the committed contract (api/openapi.yaml, generated
 * from v1) must be served by v2, and v2 must not add or drop any.
 */
@QuarkusTest
class OpenApiContractTest {

    private static final Pattern PATH = Pattern.compile("^  (/\\S*):\\s*$");
    private static final Pattern METHOD = Pattern.compile("^    (get|post|put|delete|patch):\\s*$");

    @Test
    void servesTheSameOperationsAsTheCommittedContract() throws IOException {
        String committed = Files.readString(Path.of("api/openapi.yaml"));
        String served = given().when().get("/openapi").then().statusCode(200).extract().asString();

        assertThat(operations(served)).isEqualTo(operations(committed));
    }

    private static Set<String> operations(String yaml) {
        Set<String> ops = new TreeSet<>();
        String current = null;
        for (String line : yaml.split("\\R")) {
            Matcher p = PATH.matcher(line);
            if (p.matches()) {
                current = p.group(1).replaceAll("\\{[^}]+}", "{}");
                continue;
            }
            Matcher m = METHOD.matcher(line);
            if (m.matches() && current != null) {
                ops.add(m.group(1).toUpperCase() + " " + current);
            }
        }
        return ops;
    }
}
