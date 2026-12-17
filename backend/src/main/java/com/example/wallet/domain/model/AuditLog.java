package com.example.wallet.domain.model;

import java.util.UUID;

public record AuditLog(
        UUID actorUserId, String action, String entityType, UUID entityId, String requestId, String metadataJson) {}
