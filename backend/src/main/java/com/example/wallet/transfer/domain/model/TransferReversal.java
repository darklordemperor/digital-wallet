package com.example.wallet.transfer.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TransferReversal(
        UUID id,
        UUID transferId,
        UUID adminUserId,
        String idempotencyKey,
        String requestHash,
        BigDecimal amount,
        String reason,
        Instant createdAt) {}
