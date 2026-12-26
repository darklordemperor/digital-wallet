package com.example.wallet.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * @param publicKey as the WebAuthn library stores it, see {@code V31}
 * @param lastUsedAt null if never
 */
@SuppressWarnings("java:S6218") // never compared, so the arrays need no equals
public record Passkey(
        UUID id,
        UUID userId,
        byte[] credentialId,
        byte[] publicKey,
        long signCount,
        boolean backedUp,
        String name,
        Instant createdAt,
        Instant lastUsedAt) {}
