package com.example.wallet.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * @param replacedBy the token that took over; null if the token is current or its session was ended
 * @param sessionId the same for all tokens of a session
 * @param sessionStartedAt when the user signed in; the same for all tokens of a session
 * @param lastActiveAt when the user last did something, as far as the page told
 * @param userAgent what the browser said it is; may be null
 */
public record RefreshToken(
        UUID id,
        UUID userId,
        String tokenHash,
        Instant expiresAt,
        Instant revokedAt,
        Instant createdAt,
        UUID replacedBy,
        UUID sessionId,
        Instant sessionStartedAt,
        Instant lastActiveAt,
        String userAgent) {

    /** Rotated (not signed out or revoked) at or after {@code since}. */
    public boolean wasRotatedSince(Instant since) {
        return wasRotated() && !revokedAt.isBefore(since);
    }

    /** Only its owner's browser had it, and that got a newer one. Whoever shows it later may have stolen it. */
    public boolean wasRotated() {
        return replacedBy != null && isRevoked();
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }
}
