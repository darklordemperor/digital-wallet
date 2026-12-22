package com.example.wallet.audit.api;

import java.util.UUID;

public record AuditLog(
        UUID actorUserId, String action, String entityType, UUID entityId, String requestId, String metadataJson) {}
