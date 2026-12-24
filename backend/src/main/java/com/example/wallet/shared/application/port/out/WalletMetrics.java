package com.example.wallet.shared.application.port.out;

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

    /** Records an audit hash chain verification (gauges: broken 0/1, unsealed rows, last run time). */
    void auditChainVerified(boolean intact, long unsealedRows, Instant checkedAt);

    /** Records how many values of an encrypted column still use an old key (gauge per column). */
    void oldEncryptedValues(String column, long count);

    /** Records that the coming months of a table exist, and how many rows fit into no month (gauges per table). */
    void partitionsMaintained(String table, long unpartitionedRows, Instant checkedAt);
}
