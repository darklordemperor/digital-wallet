package com.example.wallet.ledger.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Result of comparing every wallet balance with the net of its ledger entries (credits minus debits), plus the
 * system-wide double-entry invariants.
 *
 * @param mismatches at most {@code sampleLimit} rows, ordered by wallet id; {@code mismatchCount} is the full count
 * @param invariants one entry per system-wide check, in a fixed order
 * @param totalWalletBalance sum of all wallet balances
 * @param totalTopups sum of all completed top-ups: the only way money enters the system
 * @param totalSentOut what went to other banks and did not come back: the only way it leaves. All wallets together
 *     hold {@code totalTopups - totalSentOut} (transfers and reversals between wallets net to zero)
 */
public record ReconciliationReport(
        Instant checkedAt,
        long walletsChecked,
        long mismatchCount,
        List<Mismatch> mismatches,
        List<InvariantCheck> invariants,
        BigDecimal totalWalletBalance,
        BigDecimal totalTopups,
        BigDecimal totalSentOut) {

    public ReconciliationReport {
        mismatches = List.copyOf(mismatches);
        invariants = List.copyOf(invariants);
    }

    public long invariantViolations() {
        return invariants.stream().mapToLong(InvariantCheck::violations).sum();
    }

    public boolean consistent() {
        return mismatchCount == 0 && invariantViolations() == 0;
    }

    public record Mismatch(UUID walletId, BigDecimal walletBalance, BigDecimal ledgerBalance) {

        public BigDecimal difference() {
            return walletBalance.subtract(ledgerBalance);
        }
    }

    /**
     * @param name stable identifier, e.g. {@code TRANSFER_PAIRS}
     * @param violations number of offending records (0 = invariant holds)
     */
    public record InvariantCheck(String name, String description, long violations) {

        public boolean holds() {
            return violations == 0;
        }
    }
}
