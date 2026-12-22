package com.example.wallet.payment.domain.model;

import java.time.Instant;
import java.util.UUID;

public record WebhookDelivery(
        UUID id,
        UUID intentId,
        String eventId,
        String eventType,
        int httpStatus,
        String deliveryStatus,
        int attemptCount,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt) {}
