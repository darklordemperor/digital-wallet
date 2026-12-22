package com.example.wallet.identity.adapter.out.security;

import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "wallet.security")
public record JwtProperties(String jwtSecret, long accessTokenTtlSeconds, long refreshTokenTtlSeconds) {

    /** HS256 needs a key of at least 256 bits. */
    static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        // Fail fast at startup instead of signing tokens with a missing or weak key.
        if (jwtSecret == null || jwtSecret.isBlank()) {
            throw new IllegalStateException(
                    "wallet.security.jwt-secret is not set; provide the JWT_SECRET environment variable");
        }
        if (jwtSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "wallet.security.jwt-secret must be at least " + MIN_SECRET_BYTES + " bytes");
        }
        if (accessTokenTtlSeconds <= 0 || refreshTokenTtlSeconds <= 0) {
            throw new IllegalStateException("JWT token TTLs must be positive");
        }
    }
}
