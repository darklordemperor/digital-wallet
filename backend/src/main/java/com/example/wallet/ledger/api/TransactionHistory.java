package com.example.wallet.ledger.api;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Consumer;

/** Streams a wallet's ledger entries, newest first, at most {@link #MAX_EXPORT_ROWS}. */
public interface TransactionHistory {

    /** Upper bound for one export, so a single request cannot stream an unbounded ledger. */
    int MAX_EXPORT_ROWS = 50_000;

    /** Streams the user's own entries; returns the rows streamed. A null type or bound means no filter. */
    int export(UUID userId, Instant from, Instant to, String type, Consumer<TransactionItem> consumer);

    /** Streams every entry of one wallet between two instants, both inclusive; returns the rows streamed. */
    int exportWallet(UUID walletId, Instant from, Instant to, Consumer<TransactionItem> consumer);
}
