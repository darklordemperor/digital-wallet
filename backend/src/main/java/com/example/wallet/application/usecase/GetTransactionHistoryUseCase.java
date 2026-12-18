package com.example.wallet.application.usecase;

import com.example.wallet.application.port.out.LedgerEntryRepository;
import com.example.wallet.application.port.out.WalletRepository;
import com.example.wallet.domain.exception.ResourceNotFoundException;
import com.example.wallet.domain.model.PagedResult;
import com.example.wallet.domain.model.TransactionItem;
import com.example.wallet.domain.model.Wallet;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetTransactionHistoryUseCase {

    private static final Set<String> ALLOWED_TYPES =
            Set.of("TOPUP", "TRANSFER_IN", "TRANSFER_OUT", "REVERSAL_IN", "REVERSAL_OUT");

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public GetTransactionHistoryUseCase(
            WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    /** Upper bound for one CSV export, so a single request cannot stream an unbounded ledger. */
    public static final int MAX_EXPORT_ROWS = 50_000;

    @Transactional(readOnly = true)
    public PagedResult<TransactionItem> execute(
            UUID userId, Instant from, Instant to, String rawType, int page, int size) {
        String normalizedType = normalizeType(rawType);
        Wallet wallet = findWallet(userId);
        return ledgerEntryRepository.findTransactions(wallet.id(), from, to, normalizedType, page, size);
    }

    /**
     * Streams the same rows as {@link #execute} (all pages, newest first, capped at {@link #MAX_EXPORT_ROWS}).
     * Validation runs before the first row reaches {@code consumer}.
     */
    @Transactional(readOnly = true)
    public int export(UUID userId, Instant from, Instant to, String rawType, Consumer<TransactionItem> consumer) {
        String normalizedType = normalizeType(rawType);
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
        Wallet wallet = findWallet(userId);
        return ledgerEntryRepository.streamTransactions(
                wallet.id(), from, to, normalizedType, MAX_EXPORT_ROWS, consumer);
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
            throw new IllegalArgumentException("Unsupported transaction type: " + rawType);
        }
        return candidate;
    }
}
