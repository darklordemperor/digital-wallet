package com.example.wallet.shared.adapter.out.metrics;

import com.example.wallet.shared.application.port.out.WalletMetrics;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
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
    private final AtomicLong auditChainBroken = new AtomicLong(-1);
    private final AtomicLong auditChainUnsealed = new AtomicLong(0);
    private final AtomicLong auditChainLastRun = new AtomicLong(0);

    private final AtomicLong bankOldestPending = new AtomicLong(0);
    private final AtomicLong bankDifferences = new AtomicLong(-1);
    private final AtomicLong bankLastCompared = new AtomicLong(0);

    private final Map<String, AtomicLong> labelled = new ConcurrentHashMap<>();
    private final MeterRegistry registry;

    public MicrometerWalletMetrics(MeterRegistry registry) {
        this.registry = registry;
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
        Gauge.builder("wallet.audit.chain.broken", auditChainBroken, AtomicLong::get)
                .description("1 when the audit log hash chain failed verification, 0 when intact (-1: not run)")
                .register(registry);
        Gauge.builder("wallet.audit.chain.unsealed", auditChainUnsealed, AtomicLong::get)
                .description("Audit rows not yet linked into the hash chain at the last verification")
                .register(registry);
        Gauge.builder("wallet.audit.chain.last.verified", auditChainLastRun, AtomicLong::get)
                .description("Epoch seconds of the last audit chain verification")
                .baseUnit("seconds")
                .register(registry);
        Gauge.builder("wallet.bank.transfers.oldest.pending", bankOldestPending, AtomicLong::get)
                .description("Age of the oldest transfer without a final answer of the other bank")
                .baseUnit("seconds")
                .register(registry);
        Gauge.builder("wallet.bank.reconciliation.differences", bankDifferences, AtomicLong::get)
                .description("Payments that differ from the list of the other bank (-1: not compared yet)")
                .register(registry);
        Gauge.builder("wallet.bank.reconciliation.last.run", bankLastCompared, AtomicLong::get)
                .description("Epoch seconds of the last comparison with the other bank")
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

    @Override
    public void auditChainVerified(boolean intact, long unsealedRows, Instant checkedAt) {
        auditChainBroken.set(intact ? 0 : 1);
        auditChainUnsealed.set(unsealedRows);
        auditChainLastRun.set(checkedAt.getEpochSecond());
    }

    @Override
    public void bankTransferFinished(String result) {
        afterCommit(() ->
                registry.counter("wallet.bank.transfers", "result", result).increment());
    }

    @Override
    public void oldestPendingBankTransfer(Duration age) {
        bankOldestPending.set(age.toSeconds());
    }

    @Override
    public void otherBankReconciled(long differences, Instant checkedAt) {
        bankDifferences.set(differences);
        bankLastCompared.set(checkedAt.getEpochSecond());
    }

    @Override
    public void oldEncryptedValues(String column, long count) {
        gauge("wallet.encryption.old.values", Tags.of("column", column)).set(count);
    }

    @Override
    public void partitionsMaintained(String table, long unpartitionedRows, Instant checkedAt) {
        gauge("wallet.partitions.default.rows", Tags.of("table", table)).set(unpartitionedRows);
        gauge("wallet.partitions.last.run.seconds", Tags.of("table", table)).set(checkedAt.getEpochSecond());
    }

    private AtomicLong gauge(String name, Tags tags) {
        return labelled.computeIfAbsent(name + tags, key -> registry.gauge(name, tags, new AtomicLong()));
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
