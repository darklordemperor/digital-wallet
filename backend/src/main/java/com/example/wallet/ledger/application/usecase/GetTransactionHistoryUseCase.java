package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.TransactionHistory;
import com.example.wallet.ledger.api.TransactionItem;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.HistoryEntry;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.CursorPage;
import com.example.wallet.shared.domain.model.HistoryCursor;
import com.example.wallet.shared.domain.model.PagedResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetTransactionHistoryUseCase implements TransactionHistory {

    private static final Set<String> ALLOWED_TYPES =
            Set.of("TOPUP", "TRANSFER_IN", "TRANSFER_OUT", "REVERSAL_IN", "REVERSAL_OUT", "BANK_OUT", "BANK_REFUND");

    private static final int EXPORT_BATCH = 500;

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final TransactionDescriber describer;

    public GetTransactionHistoryUseCase(
            WalletRepository walletRepository,
            LedgerEntryRepository ledgerEntryRepository,
            TransactionDescriber describer) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.describer = describer;
    }

    @Transactional(readOnly = true)
    public PagedResult<TransactionItem> execute(
            UUID userId, Instant from, Instant to, String rawType, int page, int size) {
        String normalizedType = normalizeType(rawType);
        Wallet wallet = findWallet(userId);
        PagedResult<HistoryEntry> rows =
                ledgerEntryRepository.findTransactions(wallet.id(), from, to, normalizedType, page, size);
        return new PagedResult<>(
                describer.describe(rows.items()), rows.page(), rows.size(), rows.totalElements(), rows.totalPages());
    }

    /** Keyset ("load more") page of the same rows as {@link #execute}; stable while new entries arrive. */
    @Transactional(readOnly = true)
    public CursorPage<TransactionItem> feed(
            UUID userId, Instant from, Instant to, String rawType, String cursor, int limit) {
        String normalizedType = normalizeType(rawType);
        HistoryCursor after = HistoryCursor.decode(cursor);
        Wallet wallet = findWallet(userId);
        List<HistoryEntry> rows =
                ledgerEntryRepository.findTransactionsBefore(wallet.id(), from, to, normalizedType, after, limit + 1);
        if (rows.size() <= limit) {
            return new CursorPage<>(describer.describe(rows), null);
        }
        List<HistoryEntry> page = rows.subList(0, limit);
        LedgerEntry last = page.get(limit - 1).entry();
        return new CursorPage<>(describer.describe(page), new HistoryCursor(last.createdAt(), last.id()).encode());
    }

    /**
     * Streams the same rows as {@link #execute} (all pages, newest first, capped at {@link #MAX_EXPORT_ROWS}).
     * Validation runs before the first row reaches {@code consumer}.
     */
    @Override
    @Transactional(readOnly = true)
    public int export(UUID userId, Instant from, Instant to, String rawType, Consumer<TransactionItem> consumer) {
        String normalizedType = normalizeType(rawType);
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidInputException("'from' must not be after 'to'");
        }
        Wallet wallet = findWallet(userId);
        return stream(wallet.id(), from, to, normalizedType, consumer);
    }

    @Override
    @Transactional(readOnly = true)
    public int exportWallet(UUID walletId, Instant from, Instant to, Consumer<TransactionItem> consumer) {
        return stream(walletId, from, to, null, consumer);
    }

    /** Describes the rows in batches, so an export needs a few lookups instead of one per row. */
    private int stream(UUID walletId, Instant from, Instant to, String type, Consumer<TransactionItem> consumer) {
        List<HistoryEntry> batch = new ArrayList<>(EXPORT_BATCH);
        int rows = ledgerEntryRepository.streamTransactions(walletId, from, to, type, MAX_EXPORT_ROWS, row -> {
            batch.add(row);
            if (batch.size() == EXPORT_BATCH) {
                describer.describe(batch).forEach(consumer);
                batch.clear();
            }
        });
        describer.describe(batch).forEach(consumer);
        return rows;
    }

    private Wallet findWallet(UUID userId) {
        return walletRepository
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
    }

    private static String normalizeType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return null;
        }
        String candidate = rawType.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_TYPES.contains(candidate)) {
            throw new InvalidInputException("Unsupported transaction type: " + rawType);
        }
        return candidate;
    }
}
