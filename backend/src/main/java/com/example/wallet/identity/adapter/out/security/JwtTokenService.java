package com.example.wallet.identity.adapter.out.security;

import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.RsaPublicJwk;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenService implements TokenService {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final JwtSigningKey signingKey;
    /** Our own key first, then the ones that are accepted while a key is being replaced. */
    private final Map<String, RsaPublicJwk> acceptedKeys = new LinkedHashMap<>();

    private final JwtProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public JwtTokenService(JwtProperties properties, Clock clock) {
        this.signingKey = JwtSigningKey.from(properties);
        acceptedKeys.put(signingKey.id(), signingKey.publicJwk());
        properties.jwtOtherPublicKeys().stream()
                .map(JwtSigningKey::parsePublicKey)
                .forEach(key -> acceptedKeys.put(key.getId(), key));
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public String generateAccessToken(User user, UUID sessionId) {
        Instant now = Instant.now(clock);
        Instant expiresAt = now.plusSeconds(properties.accessTokenTtlSeconds());
        return Jwts.builder()
                .header()
                .keyId(signingKey.id())
                .and()
                .subject(user.id().toString())
                .claim("email", user.email())
                .claim("role", user.role())
                .claim("sid", sessionId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey.privateKey(), Jwts.SIG.RS256)
                .compact();
    }

    @Override
    public Map<String, Object> publicKeySet() {
        return Map.of("keys", List.copyOf(acceptedKeys.values()));
    }

    private PublicKey publicKey(Object keyId) {
        RsaPublicJwk key = keyId instanceof String id ? acceptedKeys.get(id) : null;
        return key == null ? null : key.toKey();
    }

    @Override
    public String generateRefreshToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    @Override
    public String hashRefreshToken(String rawRefreshToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawRefreshToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    @Override
    public long accessTokenTtlSeconds() {
        return properties.accessTokenTtlSeconds();
    }

    @Override
    public long refreshTokenTtlSeconds() {
        return properties.refreshTokenTtlSeconds();
    }

    @Override
    public Instant refreshTokenExpiry(Instant sessionStartedAt, Instant now) {
        Instant sessionEnd = sessionStartedAt.plusSeconds(properties.sessionMaxSeconds());
        Instant tokenEnd = now.plusSeconds(properties.refreshTokenTtlSeconds());
        return tokenEnd.isBefore(sessionEnd) ? tokenEnd : sessionEnd;
    }

    @Override
    public Optional<AuthenticatedUser> parseAccessToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    // An unknown key id gives null, which rejects the token.
                    .keyLocator(header -> publicKey(header.get("kid")))
                    .clock(() -> Date.from(Instant.now(clock)))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            UUID userId = UUID.fromString(claims.getSubject());
            String email = claims.get("email", String.class);
            String role = claims.get("role", String.class);
            if (email == null || role == null) {
                return Optional.empty();
            }
            // Tokens of the previous version have no session.
            String sessionId = claims.get("sid", String.class);
            return Optional.of(
                    new AuthenticatedUser(userId, email, role, sessionId == null ? null : UUID.fromString(sessionId)));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
