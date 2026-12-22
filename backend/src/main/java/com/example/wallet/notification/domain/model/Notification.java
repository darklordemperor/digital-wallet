package com.example.wallet.notification.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Notification(
        UUID id,
        UUID userId,
        String type,
        String title,
        String body,
        UUID referenceId,
        Instant readAt,
        Instant createdAt) {

    public static final String TRANSFER_RECEIVED = "TRANSFER_RECEIVED";

    public boolean isRead() {
        return readAt != null;
    }
}
