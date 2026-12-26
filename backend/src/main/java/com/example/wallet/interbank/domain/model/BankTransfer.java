package com.example.wallet.interbank.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Money on its way to another bank. {@code PENDING} until that bank has given a final answer. */
public record BankTransfer(
        UUID id,
        UUID walletId,
        UUID userId,
        String requestHash,
        String accountNumber,
        String accountDisplay,
        BigDecimal amount,
        String note,
        Status status,
        String failureReason,
        int attempts,
        Instant createdAt,
        Instant finishedAt) {

    public enum Status {
        PENDING,
        COMPLETED,
        REFUNDED
    }
}
