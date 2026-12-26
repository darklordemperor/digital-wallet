package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.User;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface TokenService {

    /** The token is valid only as long as the session is, see {@link RefreshTokenRepository#isSessionActive}. */
    String generateAccessToken(User user, UUID sessionId);

    /** The keys that check access tokens, as a JSON Web Key Set. */
    Map<String, Object> publicKeySet();

    String generateRefreshToken();

    String hashRefreshToken(String rawRefreshToken);

    long accessTokenTtlSeconds();

    long refreshTokenTtlSeconds();

    /** When a refresh token issued now ends: never after the longest time a session may last. */
    Instant refreshTokenExpiry(Instant sessionStartedAt, Instant now);

    Optional<AuthenticatedUser> parseAccessToken(String token);
}
