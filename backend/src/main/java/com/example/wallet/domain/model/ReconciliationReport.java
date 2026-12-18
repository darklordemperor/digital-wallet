package com.example.wallet.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Result of comparing every wallet balance with the net of its ledger entries (credits minus debits).
 *
 * @param mismatches at most {@code sampleLimit} rows, ordered by wallet id; {@code mismatchCount} is the full count
 */
public record ReconciliationReport(
        Instant checkedAt, long walletsChecked, long mismatchCount, List<Mismatch> mismatches) {

    public ReconciliationReport {
        mismatches = List.copyOf(mismatches);
    }

    public boolean consistent() {
        return mismatchCount == 0;
    }

    public record Mismatch(UUID walletId, BigDecimal walletBalance, BigDecimal ledgerBalance) {

        public BigDecimal difference() {
            return walletBalance.subtract(ledgerBalance);
        }
    }
}
