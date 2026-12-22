package com.example.wallet.identity.adapter.out.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param jwtPrivateKey RSA private key (PKCS#8) that signs the access tokens: PEM, or only its base64 text
 * @param generateJwtKey makes a new key at every start when none is set; for development and tests only
 */
@ConfigurationProperties(prefix = "wallet.security")
public record JwtProperties(
        String jwtPrivateKey,
        @DefaultValue("false") boolean generateJwtKey,
        long accessTokenTtlSeconds,
        long refreshTokenTtlSeconds) {

    public JwtProperties {
        // Fail fast at startup instead of at the first sign-in.
        if ((jwtPrivateKey == null || jwtPrivateKey.isBlank()) && !generateJwtKey) {
            throw new IllegalStateException(
                    "wallet.security.jwt-private-key is not set; provide the JWT_PRIVATE_KEY environment variable");
        }
        if (accessTokenTtlSeconds <= 0 || refreshTokenTtlSeconds <= 0) {
            throw new IllegalStateException("JWT token TTLs must be positive");
        }
    }

    /** Never print the key. */
    @Override
    public String toString() {
        return "JwtProperties[accessTokenTtlSeconds=" + accessTokenTtlSeconds + ", refreshTokenTtlSeconds="
                + refreshTokenTtlSeconds + "]";
    }
}
