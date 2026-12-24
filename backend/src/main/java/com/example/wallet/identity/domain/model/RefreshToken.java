package com.example.wallet.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/** @param sessionStartedAt when the user signed in; the same for all tokens of a session */
public record RefreshToken(
        UUID id,
        UUID userId,
        String tokenHash,
        Instant expiresAt,
        Instant revokedAt,
        Instant createdAt,
        UUID replacedBy,
        Instant sessionStartedAt) {

    /** Rotated (not signed out or revoked) at or after {@code since}. */
    public boolean wasRotatedSince(Instant since) {
        return replacedBy != null && isRevoked() && !revokedAt.isBefore(since);
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }
}
