package com.example.wallet.ledger.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LedgerEntry(
        UUID id,
        UUID walletId,
        UUID counterpartyWalletId,
        String entryType,
        String direction,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String referenceType,
        UUID referenceId,
        Instant createdAt) {}
