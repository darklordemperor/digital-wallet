package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.ReconciliationReport;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.application.usecase.ReconcileLedgerUseCase;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LedgerReconciliationIntegrationTest {

    @Autowired
    private ReconcileLedgerUseCase reconcileLedgerUseCase;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private TransferUseCase transferUseCase;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private LedgerPosting ledgerPosting;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void postingWithoutATransactionShouldFailAndChangeNothing() {
        User user = userRepository.insert("posting-" + UUID.randomUUID() + "@example.com", "hash", "Posting User");
        Wallet wallet = walletRepository.insert(user.id());
        BigDecimal amount = new BigDecimal("10.00");
        UUID topupId = UUID.randomUUID();

        assertThatThrownBy(() -> ledgerPosting.postTopup(wallet, amount, topupId))
                .isInstanceOf(IllegalTransactionStateException.class);

        assertThat(walletRepository.findById(wallet.id()).orElseThrow().balance())
                .isEqualByComparingTo("0.00");
    }

    @Test
    void walletWhoseBalanceDriftsFromItsLedgerShouldBeReported() {
        User user = userRepository.insert("recon-" + UUID.randomUUID() + "@example.com", "hash", "Recon");
        Wallet wallet = walletRepository.insert(user.id());
        topupUseCase.execute(user.id(), "recon-" + UUID.randomUUID(), new BigDecimal("100.00"), "req");

        ReconciliationReport clean = reconcileLedgerUseCase.run();
        assertThat(clean.mismatches()).noneMatch(m -> m.walletId().equals(wallet.id()));
        assertThat(clean.walletsChecked()).isPositive();

        // Simulate a bug that changed the balance without a ledger entry.
        setBalance(wallet.id(), new BigDecimal("150.00"));
        try {
            ReconciliationReport report = reconcileLedgerUseCase.run();

            assertThat(report.consistent()).isFalse();
            assertThat(report.mismatches())
                    .filteredOn(m -> m.walletId().equals(wallet.id()))
                    .singleElement()
                    .satisfies(m -> {
                        assertThat(m.walletBalance()).isEqualByComparingTo("150.00");
                        assertThat(m.ledgerBalance()).isEqualByComparingTo("100.00");
                        assertThat(m.difference()).isEqualByComparingTo("50.00");
                    });
            assertThat(meterRegistry
                            .get("wallet.reconciliation.mismatch.count")
                            .gauge()
                            .value())
                    .isEqualTo(report.mismatchCount());
        } finally {
            // Restore so other tests sharing this database see a consistent ledger.
            setBalance(wallet.id(), new BigDecimal("100.00"));
        }
    }

    @Test
    void doubleEntryInvariantsShouldDetectOrphanLedgerRowsAndUncreditedTopups() {
        User user = userRepository.insert("invariant-" + UUID.randomUUID() + "@example.com", "hash", "Invariant");
        Wallet wallet = walletRepository.insert(user.id());
        topupUseCase.execute(user.id(), "inv-" + UUID.randomUUID(), new BigDecimal("40.00"), "req");

        // Other tests share this database (and may seed balances directly), so compare against a baseline.
        ReconciliationReport baseline = reconcileLedgerUseCase.run();
        assertThat(baseline.invariants())
                .extracting(ReconciliationReport.InvariantCheck::name)
                .containsExactly(
                        "TRANSFER_PAIRS",
                        "REVERSAL_PAIRS",
                        "TOPUP_CREDITS",
                        "BANK_DEBITS",
                        "BANK_REFUNDS",
                        ReconcileLedgerUseCase.SYSTEM_TOTAL);

        // A TRANSFER_IN credit that belongs to no transfer (half of a double entry).
        UUID orphanLedgerId = jdbcClient
                .sql("""
                        INSERT INTO ledger.ledger_entries
                            (wallet_id, entry_type, direction, amount, balance_after, reference_type, reference_id)
                        VALUES (:walletId, 'TRANSFER_IN', 'CREDIT', 5.00, 45.00, 'TRANSFER', :ref)
                        RETURNING id
                        """)
                .param("walletId", wallet.id())
                .param("ref", UUID.randomUUID())
                .query(UUID.class)
                .single();
        // A completed top-up that never credited the ledger.
        UUID uncreditedTopupId = jdbcClient
                .sql("""
                        INSERT INTO payment.topups (wallet_id, idempotency_key, request_hash, amount)
                        VALUES (:walletId, :key, :hash, 7.00)
                        RETURNING id
                        """)
                .param("walletId", wallet.id())
                .param("key", "inv-orphan-" + UUID.randomUUID())
                .param("hash", "0".repeat(64))
                .query(UUID.class)
                .single();
        try {
            ReconciliationReport report = reconcileLedgerUseCase.run();

            assertThat(report.consistent()).isFalse();
            assertThat(violations(report, "TRANSFER_PAIRS")).isEqualTo(violations(baseline, "TRANSFER_PAIRS") + 1);
            assertThat(violations(report, "TOPUP_CREDITS")).isEqualTo(violations(baseline, "TOPUP_CREDITS") + 1);
            assertThat(violations(report, "REVERSAL_PAIRS")).isEqualTo(violations(baseline, "REVERSAL_PAIRS"));
            assertThat(report.totalTopups())
                    .isEqualByComparingTo(baseline.totalTopups().add(new BigDecimal("7.00")));
            assertThat(meterRegistry
                            .get("wallet.ledger.invariant.violations")
                            .gauge()
                            .value())
                    .isEqualTo(report.invariantViolations());
        } finally {
            jdbcClient
                    .sql("DELETE FROM ledger.ledger_entries WHERE id = :id")
                    .param("id", orphanLedgerId)
                    .update();
            jdbcClient
                    .sql("DELETE FROM payment.topups WHERE id = :id")
                    .param("id", uncreditedTopupId)
                    .update();
        }

        ReconciliationReport restored = reconcileLedgerUseCase.run();
        assertThat(restored.invariantViolations()).isEqualTo(baseline.invariantViolations());
    }

    /** Each row breaks one transfer in a different way; every one must be counted. */
    @ParameterizedTest
    @CsvSource({
        "a debit for another amount, UPDATE ledger.ledger_entries SET amount = 1.00 WHERE direction = 'DEBIT'",
        "a credit for another amount, UPDATE ledger.ledger_entries SET amount = 1.00 WHERE direction = 'CREDIT'",
        "both on one wallet, UPDATE ledger.ledger_entries SET wallet_id = counterparty_wallet_id"
                + " WHERE direction = 'DEBIT'",
        "a missing credit, DELETE FROM ledger.ledger_entries WHERE direction = 'CREDIT'",
        "no entries at all, DELETE FROM ledger.ledger_entries WHERE TRUE",
    })
    void wronglyRecordedTransferShouldBeReported(String damage, String sql) {
        User sender = userRepository.insert("pair-a-" + UUID.randomUUID() + "@example.com", "hash", "Pair A");
        User recipient = userRepository.insert("pair-b-" + UUID.randomUUID() + "@example.com", "hash", "Pair B");
        walletRepository.insert(sender.id());
        walletRepository.insert(recipient.id());
        topupUseCase.execute(sender.id(), "pair-" + UUID.randomUUID(), new BigDecimal("40.00"), "req");
        UUID transferId = transferUseCase
                .execute(
                        sender.id(),
                        "pair-" + UUID.randomUUID(),
                        recipient.email(),
                        new BigDecimal("15.00"),
                        null,
                        "req")
                .transferId();

        transactionTemplate.executeWithoutResult(status -> {
            long before = violations(reconcileLedgerUseCase.run(), "TRANSFER_PAIRS");
            jdbcClient
                    .sql(sql + " AND reference_type = 'TRANSFER' AND reference_id = :id")
                    .param("id", transferId)
                    .update();
            assertThat(violations(reconcileLedgerUseCase.run(), "TRANSFER_PAIRS"))
                    .as(damage)
                    .isEqualTo(before + 1);
            status.setRollbackOnly();
        });
    }

    private static long violations(ReconciliationReport report, String name) {
        return report.invariants().stream()
                .filter(check -> check.name().equals(name))
                .mapToLong(ReconciliationReport.InvariantCheck::violations)
                .sum();
    }

    private void setBalance(UUID walletId, BigDecimal balance) {
        jdbcClient
                .sql("UPDATE ledger.wallets SET balance = :balance WHERE id = :id")
                .param("balance", balance)
                .param("id", walletId)
                .update();
    }
}
