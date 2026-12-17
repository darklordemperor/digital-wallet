package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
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
    void phaseOneTablesShouldExistAfterFlywayMigration() {
        List<String> tables = jdbcClient
                .sql("SELECT tablename FROM pg_tables WHERE schemaname = 'public'")
                .query(String.class)
                .list();

        assertThat(tables)
                .contains(
                        "users",
                        "wallets",
                        "refresh_tokens",
                        "topups",
                        "transfers",
                        "ledger_entries",
                        "audit_logs",
                        "outbox_events");
    }
}
