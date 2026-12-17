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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetTransactionHistoryUseCase {

    private static final Set<String> ALLOWED_TYPES = Set.of("TOPUP", "TRANSFER_IN", "TRANSFER_OUT");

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
        Wallet wallet = walletRepository
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));

        String normalizedType = null;
        if (rawType != null && !rawType.isBlank()) {
            String candidate = rawType.trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_TYPES.contains(candidate)) {
                throw new IllegalArgumentException("Unsupported transaction type: " + rawType);
            }
            normalizedType = candidate;
        }

        return ledgerEntryRepository.findTransactions(wallet.id(), from, to, normalizedType, page, size);
    }
}
