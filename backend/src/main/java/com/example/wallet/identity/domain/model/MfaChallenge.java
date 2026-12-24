package com.example.wallet.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Second login step: issued after a correct password when 2FA is on; redeemed with a TOTP or recovery code. */
public record MfaChallenge(UUID id, UUID userId, Instant expiresAt, int attempts, Instant consumedAt) {

    public boolean usable(Instant now, int maxAttempts) {
        return consumedAt == null && expiresAt.isAfter(now) && attempts < maxAttempts;
    }
}
