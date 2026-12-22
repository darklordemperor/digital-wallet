package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.TransactionHistory;
import com.example.wallet.ledger.api.TransactionItem;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.CursorPage;
import com.example.wallet.shared.domain.model.HistoryCursor;
import com.example.wallet.shared.domain.model.PagedResult;
import java.time.Instant;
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
            Set.of("TOPUP", "TRANSFER_IN", "TRANSFER_OUT", "REVERSAL_IN", "REVERSAL_OUT");

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public GetTransactionHistoryUseCase(
            WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional(readOnly = true)
    public PagedResult<TransactionItem> execute(
            UUID userId, Instant from, Instant to, String rawType, int page, int size) {
        String normalizedType = normalizeType(rawType);
        Wallet wallet = findWallet(userId);
        return ledgerEntryRepository.findTransactions(wallet.id(), from, to, normalizedType, page, size);
    }

    /** Keyset ("load more") page of the same rows as {@link #execute}; stable while new entries arrive. */
    @Transactional(readOnly = true)
    public CursorPage<TransactionItem> feed(
            UUID userId, Instant from, Instant to, String rawType, String cursor, int limit) {
        String normalizedType = normalizeType(rawType);
        HistoryCursor after = HistoryCursor.decode(cursor);
        Wallet wallet = findWallet(userId);
        List<TransactionItem> rows =
                ledgerEntryRepository.findTransactionsBefore(wallet.id(), from, to, normalizedType, after, limit + 1);
        if (rows.size() <= limit) {
            return new CursorPage<>(rows, null);
        }
        List<TransactionItem> page = rows.subList(0, limit);
        TransactionItem last = page.get(limit - 1);
        return new CursorPage<>(List.copyOf(page), new HistoryCursor(last.createdAt(), last.id()).encode());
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
        return ledgerEntryRepository.streamTransactions(
                wallet.id(), from, to, normalizedType, MAX_EXPORT_ROWS, consumer);
    }

    @Override
    @Transactional(readOnly = true)
    public int exportWallet(UUID walletId, Instant from, Instant to, Consumer<TransactionItem> consumer) {
        return ledgerEntryRepository.streamTransactions(walletId, from, to, null, MAX_EXPORT_ROWS, consumer);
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
