package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.identity.application.port.out.SecretCipher;
import com.example.wallet.shared.adapter.out.crypto.KeyedPersonalDataCipher;
import com.example.wallet.shared.application.port.out.EncryptedColumns;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import com.example.wallet.shared.application.usecase.ReencryptUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** The second step of a key replacement: the new key is current, and stored values still use the old one. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        properties = {
            "wallet.personal-data.key=" + ReencryptionIntegrationTest.NEW_KEY,
            "wallet.personal-data.other-keys=" + ReencryptionIntegrationTest.OLD_KEY,
            "wallet.personal-data.index-key=" + ReencryptionIntegrationTest.OLD_KEY,
            "wallet.audit-chain.key=" + ReencryptionIntegrationTest.OLD_KEY,
            "wallet.reencryption.delay=PT24H"
        })
class ReencryptionIntegrationTest {

    static final String OLD_KEY = "b2xkLWtleS1vZi10aGlydHktdHdvLWJ5dGVzLS0tLS0=";
    static final String NEW_KEY = "bmV3LWtleS1vZi10aGlydHktdHdvLWJ5dGVzLS0tLS0=";

    private final PersonalDataCipher oldCipher = new KeyedPersonalDataCipher(OLD_KEY, "", "", "", "");
    private final PersonalDataCipher newCipher = new KeyedPersonalDataCipher(NEW_KEY, "", "", "", OLD_KEY);

    @Autowired
    private ReencryptUseCase reencrypt;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private List<EncryptedColumns> modules;

    @Autowired
    private SecretCipher secretCipher;

    @Test
    void storedValuesShouldMoveToTheNewKeyInSeveralBatchesAndSkipLockedRows() {
        UUID user = jdbcClient
                .sql("INSERT INTO identity.users (email, password_hash, full_name) VALUES (:email, 'x', 'A')"
                        + " RETURNING id")
                .param("email", UUID.randomUUID() + "@x.test")
                .query(UUID.class)
                .single();
        // More than one batch, in both formats.
        for (int i = 0; i < 1100; i++) {
            String number = "%010d".formatted(i);
            String sealed = oldCipher.encrypt(number);
            jdbcClient
                    .sql("INSERT INTO recipient.saved_recipients (owner_user_id, recipient_type, recipient_value,"
                            + " recipient_value_index, nickname)"
                            + " VALUES (:user, 'PROMPTPAY_PHONE', :value, :index, :number)")
                    .param("user", user)
                    .param("value", i % 2 == 0 ? sealed : "v1:" + sealed.substring(sealed.lastIndexOf(':') + 1))
                    .param("index", oldCipher.index(number))
                    .param("number", number)
                    .update();
        }

        // A transaction that holds a row does not stop the others; the next run gets it.
        transaction.executeWithoutResult(status -> {
            jdbcClient
                    .sql("SELECT id FROM recipient.saved_recipients WHERE nickname = '0000000007' FOR UPDATE")
                    .query(UUID.class)
                    .single();
            assertThat(inAnotherThread()).isEqualTo(1);
        });
        assertThat(gauge()).isEqualTo(1);
        assertThat(reencrypt.run()).isZero();
        assertThat(gauge()).isZero();

        // Readable with the new key alone, and still found by the old index.
        List<String[]> rows = jdbcClient
                .sql("SELECT nickname, recipient_value, recipient_value_index FROM recipient.saved_recipients"
                        + " WHERE owner_user_id = :user")
                .param("user", user)
                .query((rs, n) -> new String[] {rs.getString(1), rs.getString(2), rs.getString(3)})
                .list();
        assertThat(rows).hasSize(1100).allSatisfy(row -> {
            assertThat(newCipher.decrypt(row[1])).isEqualTo(row[0]);
            assertThat(newCipher.index(row[0])).isEqualTo(row[2]);
        });
    }

    @Test
    void everyEncryptedColumnShouldBeListedAndRefusePlainText() {
        Set<String> listed = modules.stream()
                .flatMap(module -> module.columns().stream())
                .map(column -> column.table() + "." + column.column())
                .collect(Collectors.toSet());
        // The constraints of V24 and V32 name the columns; the 2FA secret has none.
        Set<String> constrained = Set.copyOf(jdbcClient
                .sql("SELECT n.nspname || '.' || t.relname || '.' || a.attname FROM pg_constraint c"
                        + " JOIN pg_class t ON t.oid = c.conrelid JOIN pg_namespace n ON n.oid = t.relnamespace"
                        + " JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = ANY (c.conkey)"
                        + " WHERE c.conname LIKE '%_encrypted_check'")
                .query(String.class)
                .list());
        assertThat(constrained).hasSize(6);
        assertThat(listed)
                .containsAll(constrained)
                .contains("identity.user_totp.secret_ciphertext")
                .hasSize(7);
        assertThat(secretCipher.hasOtherKeys()).isFalse();

        assertThatThrownBy(() -> jdbcClient
                        .sql("INSERT INTO recipient.saved_recipients (owner_user_id, recipient_type, recipient_value,"
                                + " recipient_value_index, nickname) VALUES (uuidv7(), 'PROMPTPAY_PHONE', '0811111111',"
                                + " repeat('a', 64), 'x')")
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("saved_recipients_encrypted_check");
    }

    private long inAnotherThread() {
        return CompletableFuture.supplyAsync(reencrypt::run).join();
    }

    private double gauge() {
        return meterRegistry
                .get("wallet.encryption.old.values")
                .tag("column", "recipient.saved_recipients.recipient_value")
                .gauge()
                .value();
    }
}
