package com.example.wallet.identity.adapter.out.security;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param jwtPrivateKey RSA private key (PKCS#8) that signs the access tokens: PEM, or only its base64 text
 * @param jwtOtherPublicKeys public keys (X.509, base64) of tokens that are accepted besides those of our own key: the
 *     next or the previous key while it is being replaced
 * @param generateJwtKey makes a new key at every start when none is set; for development and tests only
 * @param sessionMaxSeconds how long after signing in the user has to sign in again, however active
 */
@ConfigurationProperties(prefix = "wallet.security")
public record JwtProperties(
        String jwtPrivateKey,
        @DefaultValue({}) List<String> jwtOtherPublicKeys,
        @DefaultValue("false") boolean generateJwtKey,
        long accessTokenTtlSeconds,
        long refreshTokenTtlSeconds,
        @DefaultValue("43200") long sessionMaxSeconds) {

    public JwtProperties {
        // Fail fast at startup instead of at the first sign-in.
        if ((jwtPrivateKey == null || jwtPrivateKey.isBlank()) && !generateJwtKey) {
            throw new IllegalStateException(
                    "wallet.security.jwt-private-key is not set; provide the JWT_PRIVATE_KEY environment variable");
        }
        if (accessTokenTtlSeconds <= 0 || refreshTokenTtlSeconds <= 0 || sessionMaxSeconds <= 0) {
            throw new IllegalStateException("JWT token TTLs must be positive");
        }
        // The cookies live as long as the token, so they do not outlive the session either.
        refreshTokenTtlSeconds = Math.min(refreshTokenTtlSeconds, sessionMaxSeconds);
    }

    /** Never print the key. */
    @Override
    public String toString() {
        return "JwtProperties[accessTokenTtlSeconds=" + accessTokenTtlSeconds + ", refreshTokenTtlSeconds="
                + refreshTokenTtlSeconds + ", sessionMaxSeconds=" + sessionMaxSeconds + "]";
    }
}
