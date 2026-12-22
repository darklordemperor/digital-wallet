package com.example.wallet.shared.domain.model;

import java.time.Instant;
import java.util.UUID;

public record OutboxEvent(
        UUID id,
        String aggregateType,
        UUID aggregateId,
        String eventType,
        String payloadJson,
        Instant publishedAt,
        Instant createdAt,
        String traceParent) {}
