package com.example.wallet.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/** A refresh token to store; the fields are those of {@link RefreshToken}. */
public record NewRefreshToken(
        UUID userId,
        String tokenHash,
        Instant expiresAt,
        UUID sessionId,
        Instant sessionStartedAt,
        Instant lastActiveAt,
        String userAgent) {}
