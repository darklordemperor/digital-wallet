package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** V23 may only drop the old tables of the notification service when nothing is lost. */
@Testcontainers
class DropNotificationSchemaMigrationTest {

    @Container
    private final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    private JdbcTemplate jdbc;

    @BeforeEach
    void tablesOfVersion22() {
        jdbc = new JdbcTemplate(
                new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()));
        migrateTo("22");
        assertThat(exists("notification.mock_emails")).isTrue();
    }

    @Test
    void shouldDropEmptyTables() {
        migrateTo("23");
        assertThat(exists("notification.mock_emails")).isFalse();
        assertThat(jdbc.queryForObject("SELECT to_regnamespace('notification') IS NULL", Boolean.class))
                .isTrue();
    }

    @Test
    void shouldKeepRows() {
        jdbc.execute("INSERT INTO notification.mock_emails (user_id, to_email, subject, body)"
                + " VALUES (uuidv7(), 'old@example.com', 'Old', 'Old body')");
        migrateTo("23");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification.mock_emails", Long.class))
                .isOne();
        assertThat(exists("notification.notifications")).isTrue();
    }

    @Test
    void shouldKeepTablesTheServiceHasUsed() {
        jdbc.execute("CREATE TABLE notification.flyway_schema_history (id INT)");
        migrateTo("23");
        assertThat(exists("notification.notifications")).isTrue();
    }

    private void migrateTo(String version) {
        Flyway.configure()
                .dataSource(jdbc.getDataSource())
                .locations("classpath:db/migration")
                .target(version)
                .load()
                .migrate();
    }

    private boolean exists(String table) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT to_regclass(?) IS NOT NULL", Boolean.class, table));
    }
}
