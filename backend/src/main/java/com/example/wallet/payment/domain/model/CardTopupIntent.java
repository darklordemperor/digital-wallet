package com.example.wallet.payment.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CardTopupIntent(
        UUID id,
        UUID walletId,
        UUID userId,
        String idempotencyKey,
        String requestHash,
        BigDecimal amount,
        String cardBrand,
        String cardLast4,
        int expMonth,
        int expYear,
        String holderName,
        boolean saveCard,
        String cardNickname,
        String otpHash,
        String otpRef,
        int otpAttempts,
        Instant expiresAt,
        String status,
        String providerEventId,
        String failureReason,
        UUID topupId,
        Instant createdAt,
        Instant updatedAt) {}
