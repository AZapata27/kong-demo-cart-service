package io.quind.demo.cart.api;

import javax.sql.DataSource;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;

/** Runs a SQL script from the test classpath, statement by statement. */
final class TestDatabase {

    private TestDatabase() {
    }

    static void run(DataSource dataSource, String resource) throws Exception {
        String script;
        try (InputStream in = TestDatabase.class.getResourceAsStream(resource)) {
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            for (String sql : script.replaceAll("(?m)^--.*$", "").split(";")) {
                if (!sql.isBlank()) {
                    statement.execute(sql);
                }
            }
        }
    }
}
