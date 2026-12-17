package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.LedgerEntry;
import com.example.wallet.domain.model.PagedResult;
import com.example.wallet.domain.model.TransactionItem;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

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

    PagedResult<TransactionItem> findTransactions(
            UUID walletId, Instant from, Instant to, String entryType, int page, int size);
}
