package com.example.wallet.transfer.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Transfer(
        UUID id,
        UUID fromWalletId,
        UUID toWalletId,
        String idempotencyKey,
        String requestHash,
        BigDecimal amount,
        String note,
        String status,
        Instant createdAt) {}
