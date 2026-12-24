package com.example.wallet.admin.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AdminTransactionView(
        UUID entryId,
        UUID referenceId,
        String entryType,
        String direction,
        String userEmail,
        String counterpartyEmail,
        BigDecimal amount,
        BigDecimal balanceAfter,
        String note,
        String transferStatus,
        Instant createdAt) {}
