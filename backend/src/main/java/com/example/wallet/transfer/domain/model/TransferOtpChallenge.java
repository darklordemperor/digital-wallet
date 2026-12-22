package com.example.wallet.transfer.domain.model;

import java.time.Instant;
import java.util.UUID;

public record TransferOtpChallenge(
        UUID id,
        UUID userId,
        String codeHash,
        String fingerprint,
        String reference,
        Instant expiresAt,
        int attempts,
        Instant consumedAt) {

    public boolean usable(Instant now, int maxAttempts) {
        return consumedAt == null && expiresAt.isAfter(now) && attempts < maxAttempts;
    }
}
