package com.example.wallet.reporting.domain.model;

import com.example.wallet.ledger.api.LedgerTotals;
import com.example.wallet.ledger.api.LedgerTotals.Totals;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Totals of one wallet's ledger for one closed Bangkok month. Serializable because it is stored in the
 * report cache (Redis); it is a report only, never used to authorize a transfer or an OTP.
 */
public record MonthlySummary(
        UUID walletId,
        YearMonth month,
        BigDecimal totalIn,
        BigDecimal totalOut,
        BigDecimal topups,
        long entryCount,
        Instant computedAt)
        implements Serializable {

    public static MonthlySummary of(UUID walletId, BangkokMonth month, LedgerTotals totals, Instant computedAt) {
        Totals sums = totals.between(walletId, month.start(), month.endExclusive());
        return new MonthlySummary(
                walletId, month.month(), sums.totalIn(), sums.totalOut(), sums.topups(), sums.entryCount(), computedAt);
    }
}
