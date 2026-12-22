package com.example.wallet.ledger.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Wallet(
        UUID id,
        UUID userId,
        BigDecimal balance,
        String currency,
        String status,
        Instant createdAt,
        Instant updatedAt) {}
