package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.ledger.application.port.out.WalletRepository;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/** What the wallet lock (FOR NO KEY UPDATE) has to keep out, and what it lets through. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = "spring.datasource.hikari.connection-init-sql=SET lock_timeout = '500ms'")
class WalletLockIntegrationTest {

    @Autowired
    private WalletRepository wallets;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TransactionTemplate transactions;

    @Test
    void aLockedWalletShouldKeepOutOtherMoneyMovesButNotRowsThatOnlyReferToIt() {
        UUID user = jdbcClient
                .sql("INSERT INTO identity.users (email, password_hash, full_name) VALUES (:email, 'x', 'A')"
                        + " RETURNING id")
                .param("email", UUID.randomUUID() + "@x.test")
                .query(UUID.class)
                .single();
        UUID wallet = jdbcClient
                .sql("INSERT INTO ledger.wallets (user_id) VALUES (:user) RETURNING id")
                .param("user", user)
                .query(UUID.class)
                .single();

        transactions.executeWithoutResult(status -> {
            wallets.findByIdForUpdate(wallet).orElseThrow();

            assertThatThrownBy(() -> elsewhere(() -> wallets.findByIdForUpdate(wallet)))
                    .hasStackTraceContaining("lock timeout");
            assertThatThrownBy(() -> elsewhere(() -> wallets.findByUserIdForUpdate(user)))
                    .hasStackTraceContaining("lock timeout");
            assertThatThrownBy(() -> elsewhere(() -> wallets.updateStatus(wallet, "FROZEN")))
                    .hasStackTraceContaining("lock timeout");

            elsewhere(() -> jdbcClient
                    .sql("INSERT INTO reporting.daily_wallet_summaries (wallet_id, summary_date) VALUES (:id, now())")
                    .param("id", wallet)
                    .update());
        });
        assertThat(jdbcClient
                        .sql("SELECT status FROM ledger.wallets WHERE id = :id")
                        .param("id", wallet)
                        .query(String.class)
                        .single())
                .isEqualTo("ACTIVE");
    }

    /** In another connection. */
    private void elsewhere(Runnable work) throws CompletionException {
        CompletableFuture.runAsync(() -> transactions.executeWithoutResult(status -> work.run()))
                .orTimeout(10, TimeUnit.SECONDS)
                .join();
    }
}
