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
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.IllegalTransactionStateException;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LedgerReconciliationIntegrationTest {

    @Autowired
    private ReconcileLedgerUseCase reconcileLedgerUseCase;

    @Autowired
    private TopupUseCase topupUseCase;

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
                        ReconcileLedgerUseCase.TRANSFER_PAIRS,
                        ReconcileLedgerUseCase.REVERSAL_PAIRS,
                        ReconcileLedgerUseCase.TOPUP_CREDITS,
                        ReconcileLedgerUseCase.SYSTEM_TOTAL);

        // A TRANSFER_IN credit that belongs to no transfer (half of a double entry).
        UUID orphanLedgerId = jdbcClient
                .sql("""
                        INSERT INTO ledger_entries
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
                        INSERT INTO topups (wallet_id, idempotency_key, request_hash, amount)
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
            assertThat(violations(report, ReconcileLedgerUseCase.TRANSFER_PAIRS))
                    .isEqualTo(violations(baseline, ReconcileLedgerUseCase.TRANSFER_PAIRS) + 1);
            assertThat(violations(report, ReconcileLedgerUseCase.TOPUP_CREDITS))
                    .isEqualTo(violations(baseline, ReconcileLedgerUseCase.TOPUP_CREDITS) + 1);
            assertThat(violations(report, ReconcileLedgerUseCase.REVERSAL_PAIRS))
                    .isEqualTo(violations(baseline, ReconcileLedgerUseCase.REVERSAL_PAIRS));
            assertThat(report.totalTopups())
                    .isEqualByComparingTo(baseline.totalTopups().add(new BigDecimal("7.00")));
            assertThat(meterRegistry
                            .get("wallet.ledger.invariant.violations")
                            .gauge()
                            .value())
                    .isEqualTo(report.invariantViolations());
        } finally {
            jdbcClient
                    .sql("DELETE FROM ledger_entries WHERE id = :id")
                    .param("id", orphanLedgerId)
                    .update();
            jdbcClient
                    .sql("DELETE FROM topups WHERE id = :id")
                    .param("id", uncreditedTopupId)
                    .update();
        }

        ReconciliationReport restored = reconcileLedgerUseCase.run();
        assertThat(restored.invariantViolations()).isEqualTo(baseline.invariantViolations());
    }

    private static long violations(ReconciliationReport report, String name) {
        return report.invariants().stream()
                .filter(check -> check.name().equals(name))
                .mapToLong(ReconciliationReport.InvariantCheck::violations)
                .sum();
    }

    private void setBalance(UUID walletId, BigDecimal balance) {
        jdbcClient
                .sql("UPDATE wallets SET balance = :balance WHERE id = :id")
                .param("balance", balance)
                .param("id", walletId)
                .update();
    }
}
