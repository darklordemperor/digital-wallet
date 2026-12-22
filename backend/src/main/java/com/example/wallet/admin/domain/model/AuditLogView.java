package com.example.wallet.admin.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Read model for the admin audit log list; {@code metadataJson} is the stored JSONB as text. */
public record AuditLogView(
        UUID id,
        UUID actorUserId,
        String actorEmail,
        String action,
        String entityType,
        UUID entityId,
        String requestId,
        String metadataJson,
        Instant createdAt) {}
