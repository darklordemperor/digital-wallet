package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class FlywaySchemaMigrationTest {

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void everyModuleShouldHaveItsTablesInItsOwnSchema() {
        Map<String, Set<String>> tables = new HashMap<>();
        jdbcClient
                .sql("SELECT schemaname, tablename FROM pg_tables"
                        + " WHERE schemaname NOT IN ('pg_catalog', 'information_schema', 'public')")
                .query((rs, rowNum) -> tables.computeIfAbsent(rs.getString(1), key -> new HashSet<>())
                        .add(rs.getString(2)))
                .list();

        // Still here for the notification service, which adopts them with their rows.
        assertThat(tables)
                .as("V23 drops the empty tables of the notification service")
                .doesNotContainKey("notification");
        assertThat(tables).isEqualTo(TableOwnershipTest.OWNED_TABLES);
    }

    @Test
    void publicSchemaShouldOnlyHaveTheTablesOfFlywayAndSpringBatch() {
        List<String> tables = jdbcClient
                .sql("SELECT tablename FROM pg_tables WHERE schemaname = 'public'")
                .query(String.class)
                .list();

        assertThat(tables)
                .contains("flyway_schema_history")
                .allMatch(table -> table.equals("flyway_schema_history") || table.startsWith("batch_"));
    }
}
