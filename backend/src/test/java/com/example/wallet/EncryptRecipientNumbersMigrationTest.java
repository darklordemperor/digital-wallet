package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.config.EncryptRecipientNumbersMigration;
import com.example.wallet.shared.adapter.out.crypto.KeyedPersonalDataCipher;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Upgrades a database that still has plain numbers, the way an existing installation does. */
@Testcontainers
class EncryptRecipientNumbersMigrationTest {

    private static final String PHONE = "0811111111";
    private static final String OLD_HASH = "a".repeat(64);

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    private final KeyedPersonalDataCipher cipher =
            new KeyedPersonalDataCipher(Base64.getEncoder().encodeToString(new byte[32]), "", "", "", "");

    @Test
    void existingNumbersShouldBeEncryptedAndStillBeFoundAndUnique() {
        DriverManagerDataSource dataSource =
                new DriverManagerDataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
        JdbcClient jdbc = JdbcClient.create(dataSource);
        Flyway.configure().dataSource(dataSource).target("18").load().migrate();
        UUID user = insert(jdbc, "INSERT INTO users (email, password_hash, full_name) VALUES ('a@x.test', 'x', 'A')");
        UUID wallet = insert(jdbc, "INSERT INTO wallets (user_id) VALUES ('" + user + "')");
        UUID other = insert(jdbc, "INSERT INTO users (email, password_hash, full_name) VALUES ('b@x.test', 'x', 'B')");
        UUID otherWallet = insert(jdbc, "INSERT INTO wallets (user_id) VALUES ('" + other + "')");
        insert(
                jdbc,
                "INSERT INTO payment_aliases (wallet_id, alias_type, alias_value) VALUES ('" + wallet
                        + "', 'PROMPTPAY_PHONE', '" + PHONE + "')");
        insert(
                jdbc,
                "INSERT INTO saved_recipients (owner_user_id, recipient_type, recipient_value, nickname) VALUES ('"
                        + other + "', 'PROMPTPAY_PHONE', '" + PHONE + "', 'A')");
        String transfer = "INSERT INTO transfers (from_wallet_id, to_wallet_id, idempotency_key, request_hash, amount,"
                + " recipient_type, recipient_value) VALUES ('" + otherWallet + "', '" + wallet + "', ";
        insert(jdbc, transfer + "'k1', '" + OLD_HASH + "', 5, 'PROMPTPAY_PHONE', '" + PHONE + "')");
        insert(jdbc, transfer + "'k2', '" + OLD_HASH + "', 5, NULL, NULL)");

        Flyway.configure()
                .dataSource(dataSource)
                .javaMigrations(new EncryptRecipientNumbersMigration(cipher))
                .target("19")
                .load()
                .migrate();

        // V19 keeps its format; the test uses the same for new rows.

        for (String column : List.of("payment_aliases.alias_value", "saved_recipients.recipient_value")) {
            String table = column.substring(0, column.indexOf('.'));
            assertThat(cipher.decrypt(text(jdbc, "SELECT " + column + " FROM " + table)))
                    .isEqualTo(PHONE);
            assertThat(text(jdbc, "SELECT " + column + "_index FROM " + table)).isEqualTo(cipher.index(PHONE));
        }
        assertThat(cipher.decrypt(text(jdbc, "SELECT recipient_value FROM transfers WHERE idempotency_key = 'k1'")))
                .isEqualTo(PHONE);
        assertThat(jdbc.sql("SELECT COUNT(*) FROM transfers WHERE recipient_value IS NULL AND request_hash = :hash")
                        .param("hash", cipher.index(OLD_HASH))
                        .query(Integer.class)
                        .single())
                .isEqualTo(1);

        // The number is still taken, and plain text can no longer be stored by mistake.
        String alias = "INSERT INTO payment_aliases (wallet_id, alias_type, alias_value, alias_value_index) VALUES ('"
                + otherWallet + "', 'PROMPTPAY_PHONE', '";
        assertThatThrownBy(() -> insert(jdbc, alias + "v1:x', '" + cipher.index(PHONE) + "')"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("payment_aliases_unique");
        assertThatThrownBy(() -> insert(jdbc, alias + "0822222222', '" + cipher.index("0822222222") + "')"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("payment_aliases_encrypted_check");
    }

    private static UUID insert(JdbcClient jdbc, String sql) {
        return jdbc.sql(sql + " RETURNING id").query(UUID.class).single();
    }

    private static String text(JdbcClient jdbc, String sql) {
        return jdbc.sql(sql).query(String.class).single();
    }
}
