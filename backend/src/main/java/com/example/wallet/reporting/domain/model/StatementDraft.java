package com.example.wallet.reporting.domain.model;

import com.example.wallet.ledger.domain.model.TransactionItem;
import java.util.List;
import java.util.UUID;

/** Everything needed to render one wallet's statement for one month, read in one place. */
public record StatementDraft(
        UUID walletId, UUID userId, String ownerEmail, MonthlySummary summary, List<TransactionItem> items) {}
