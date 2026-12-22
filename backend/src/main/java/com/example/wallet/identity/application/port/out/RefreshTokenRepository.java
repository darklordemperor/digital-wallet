package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {

    RefreshToken insert(UUID userId, String tokenHash, Instant expiresAt);

    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

    void revoke(UUID tokenId, Instant revokedAt);

    /** Revokes every not-yet-revoked token of the user; returns rows revoked. */
    int revokeAllActiveForUser(UUID userId, Instant revokedAt);
}
