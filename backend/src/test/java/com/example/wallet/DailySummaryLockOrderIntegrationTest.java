package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.reporting.adapter.in.kafka.DailySummaryConsumer;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The first summary row of a wallet's day locks the wallet through its foreign key. Transfers lock both wallets in the
 * order of their ids, so the consumer must take them in that order too, or each can wait for the other.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DailySummaryLockOrderIntegrationTest {

    @Autowired
    private DailySummaryConsumer consumer;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private TransactionTemplate transactions;

    @Test
    void summaryOfAPaymentToTheLowerWalletShouldNotDeadlockWithATransfer() throws Exception {
        newWallet();
        newWallet();
        List<UUID> wallets = jdbcClient
                .sql("SELECT id FROM ledger.wallets ORDER BY id DESC LIMIT 2")
                .query(UUID.class)
                .list();
        UUID higher = wallets.get(0);
        UUID lower = wallets.get(1);

        CompletableFuture<Void> summary = transactions.execute(status -> {
            lock(lower); // what a transfer does first
            CompletableFuture<Void> running =
                    CompletableFuture.runAsync(() -> consumer.onTransferCompleted(payment(higher, lower)));
            waitUntilBlocked();
            lock(higher); // and second
            return running;
        });
        summary.get(10, TimeUnit.SECONDS);

        assertThat(jdbcClient
                        .sql("SELECT COUNT(*) FROM reporting.daily_wallet_summaries WHERE wallet_id IN (:ids)")
                        .param("ids", wallets)
                        .query(Long.class)
                        .single())
                .isEqualTo(2);
    }

    private void newWallet() {
        jdbcClient
                .sql("""
                        WITH u AS (
                            INSERT INTO identity.users (email, password_hash, full_name)
                            VALUES (:email, 'x', 'Lock Order') RETURNING id)
                        INSERT INTO ledger.wallets (user_id) SELECT id FROM u
                        """)
                .param("email", "lock-" + UUID.randomUUID() + "@example.com")
                .update();
    }

    private void lock(UUID wallet) {
        jdbcClient
                .sql("SELECT id FROM ledger.wallets WHERE id = :id FOR UPDATE")
                .param("id", wallet)
                .query(UUID.class)
                .single();
    }

    private void waitUntilBlocked() {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (jdbcClient
                        .sql("SELECT COUNT(*) FROM pg_locks l WHERE NOT l.granted"
                                + " AND pg_backend_pid() = ANY (pg_blocking_pids(l.pid))")
                        .query(Long.class)
                        .single()
                == 0) {
            assertThat(System.nanoTime())
                    .as("the consumer waits for the wallet")
                    .isLessThan(deadline);
            Thread.onSpinWait();
        }
    }

    private static ConsumerRecord<String, String> payment(UUID from, UUID to) {
        return new ConsumerRecord<>("wallet.transfer.completed", 0, 0, "key", """
                {"transferId":"%s","fromWalletId":"%s","toWalletId":"%s","fromUserId":"%s","toUserId":"%s",
                 "amount":"5.00","currency":"THB","occurredAt":"2026-12-23T00:00:00Z"}
                """.formatted(
                        UUID.randomUUID(), from, to, UUID.randomUUID(), UUID.randomUUID()));
    }
}
