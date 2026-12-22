package com.example.wallet.adapter.out.metrics;

import com.example.wallet.application.port.out.WalletMetrics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class MicrometerWalletMetrics implements WalletMetrics {

    private final Counter transfers;
    private final DistributionSummary transferAmount;
    private final Counter topups;
    private final DistributionSummary topupAmount;
    private final AtomicLong reconciliationMismatches;
    private final AtomicLong reconciliationLastRun;
    private final AtomicLong ledgerInvariantViolations;

    public MicrometerWalletMetrics(MeterRegistry registry) {
        this.transfers = Counter.builder("wallet.transfers.completed")
                .description("Transfers committed (idempotent replays excluded)")
                .register(registry);
        this.transferAmount = DistributionSummary.builder("wallet.transfers.amount")
                .description("Committed transfer amounts")
                .baseUnit("THB")
                .register(registry);
        this.topups = Counter.builder("wallet.topups.completed")
                .description("Top-ups committed (idempotent replays excluded)")
                .register(registry);
        this.topupAmount = DistributionSummary.builder("wallet.topups.amount")
                .description("Committed top-up amounts")
                .baseUnit("THB")
                .register(registry);
        // -1 until the first run, so "never ran" is distinguishable from "consistent".
        this.reconciliationMismatches = new AtomicLong(-1);
        this.reconciliationLastRun = new AtomicLong(0);
        Gauge.builder("wallet.reconciliation.mismatch.count", reconciliationMismatches, AtomicLong::get)
                .description("Wallets whose balance differs from their ledger at the last reconciliation (-1: not run)")
                .register(registry);
        this.ledgerInvariantViolations = new AtomicLong(-1);
        Gauge.builder("wallet.ledger.invariant.violations", ledgerInvariantViolations, AtomicLong::get)
                .description("Records violating system-wide double-entry invariants at the last reconciliation"
                        + " (-1: not run)")
                .register(registry);
        Gauge.builder("wallet.reconciliation.last.run", reconciliationLastRun, AtomicLong::get)
                .description("Epoch seconds of the last completed reconciliation")
                .baseUnit("seconds")
                .register(registry);
    }

    @Override
    public void transferCompleted(BigDecimal amount) {
        afterCommit(() -> {
            transfers.increment();
            transferAmount.record(amount.doubleValue());
        });
    }

    @Override
    public void topupCompleted(BigDecimal amount) {
        afterCommit(() -> {
            topups.increment();
            topupAmount.record(amount.doubleValue());
        });
    }

    @Override
    public void reconciliationCompleted(long mismatchCount, long invariantViolations, Instant checkedAt) {
        // Read-only check: nothing to wait for, publish immediately.
        reconciliationMismatches.set(mismatchCount);
        ledgerInvariantViolations.set(invariantViolations);
        reconciliationLastRun.set(checkedAt.getEpochSecond());
    }

    private static void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
