package com.example.wallet.ledger.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Adds up a wallet's ledger entries over a period. */
public interface LedgerTotals {

    /** Totals from {@code start} (inclusive) to {@code end} (exclusive); zeros when there are no entries. */
    Totals between(UUID walletId, Instant start, Instant end);

    record Totals(BigDecimal totalIn, BigDecimal totalOut, BigDecimal topups, long entryCount) {}
}
