package com.example.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The first start on a database where the wallet already made the tables: the rows must still be there afterwards. */
@Testcontainers
class AdoptExistingTablesMigrationTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Test
    void shouldKeepTheRowsTheWalletStored() {
        DriverManagerDataSource dataSource =
                new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("""
                CREATE SCHEMA notification;
                CREATE TABLE notification.mock_emails (
                    id UUID PRIMARY KEY DEFAULT uuidv7(), user_id UUID NOT NULL, to_email VARCHAR(255) NOT NULL,
                    subject VARCHAR(200) NOT NULL, body TEXT NOT NULL, created_at TIMESTAMPTZ NOT NULL DEFAULT NOW());
                INSERT INTO notification.mock_emails (user_id, to_email, subject, body)
                VALUES (uuidv7(), 'old@example.com', 'Old', 'Old body');
                """);

        // The settings of application.yml.
        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .schemas("notification")
                .baselineOnMigrate(true)
                .baselineVersion("0")
                .load();
        flyway.migrate();

        assertThat(jdbc.queryForObject("SELECT subject FROM notification.mock_emails", String.class))
                .isEqualTo("Old");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notification.notifications", Long.class))
                .isZero();
        assertThat(flyway.migrate().migrationsExecuted).isZero();
    }
}
