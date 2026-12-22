package com.example.wallet.ledger.application.port.out;

import com.example.wallet.ledger.api.LedgerTotals.Totals;
import com.example.wallet.ledger.domain.model.HistoryEntry;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import com.example.wallet.shared.domain.model.HistoryCursor;
import com.example.wallet.shared.domain.model.PagedResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public interface LedgerEntryRepository {

    LedgerEntry insert(
            UUID walletId,
            UUID counterpartyWalletId,
            String entryType,
            String direction,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String referenceType,
            UUID referenceId);

    Optional<LedgerEntry> findByReferenceAndWalletId(String referenceType, UUID referenceId, UUID walletId);

    PagedResult<HistoryEntry> findTransactions(
            UUID walletId, Instant from, Instant to, String entryType, int page, int size);

    /**
     * Keyset page: up to {@code limit} rows strictly older than {@code after} (newest first), using the
     * {@code (wallet_id, created_at DESC, id DESC)} index instead of OFFSET. {@code after} null = first page.
     */
    List<HistoryEntry> findTransactionsBefore(
            UUID walletId, Instant from, Instant to, String entryType, HistoryCursor after, int limit);

    /** Totals from {@code start} (inclusive) to {@code end} (exclusive). */
    Totals sumBetween(UUID walletId, Instant start, Instant end);

    /** Streams matching rows newest first to {@code consumer}, at most {@code maxRows}; returns rows streamed. */
    int streamTransactions(
            UUID walletId, Instant from, Instant to, String entryType, int maxRows, Consumer<HistoryEntry> consumer);
}
