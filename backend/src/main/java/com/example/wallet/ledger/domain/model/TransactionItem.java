package com.example.wallet.ledger.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransactionItem(
        UUID id,
        String entryType,
        String direction,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String counterpartyEmail,
        UUID referenceId,
        String note,
        Instant createdAt) {}
