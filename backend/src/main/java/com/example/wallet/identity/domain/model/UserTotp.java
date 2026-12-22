package com.example.wallet.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/** @param enabledAt {@code null} while set-up is pending confirmation */
public record UserTotp(UUID userId, String secretCiphertext, Instant enabledAt, Long lastUsedStep) {

    public boolean enabled() {
        return enabledAt != null;
    }
}
