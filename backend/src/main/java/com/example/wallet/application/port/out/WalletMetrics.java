package com.example.wallet.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Business metrics. Implementations must only count work that actually commits: calls made inside a
 * transaction take effect after commit, and are dropped on rollback.
 */
public interface WalletMetrics {

    void transferCompleted(BigDecimal amount);

    void topupCompleted(BigDecimal amount);

    /**
     * Records the outcome of a ledger reconciliation run (gauges: mismatch count, double-entry invariant violations,
     * last run time).
     */
    void reconciliationCompleted(long mismatchCount, long invariantViolations, Instant checkedAt);
}
