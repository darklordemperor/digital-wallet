package com.example.wallet.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

public record RefreshToken(
        UUID id, UUID userId, String tokenHash, Instant expiresAt, Instant revokedAt, Instant createdAt) {

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }
}
