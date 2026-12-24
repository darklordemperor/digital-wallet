package com.example.wallet.payment.domain.model;

import java.time.Instant;
import java.util.UUID;

public record SavedCard(
        UUID id,
        UUID userId,
        String cardToken,
        String brand,
        String last4,
        int expMonth,
        int expYear,
        String holderName,
        String nickname,
        Instant createdAt) {}
