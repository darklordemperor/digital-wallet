package com.example.wallet.payment.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Topup(
        UUID id,
        UUID walletId,
        String idempotencyKey,
        String requestHash,
        BigDecimal amount,
        String status,
        Instant createdAt) {}
