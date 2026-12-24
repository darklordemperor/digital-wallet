package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {

    RefreshToken insert(UUID userId, String tokenHash, Instant expiresAt, Instant sessionStartedAt);

    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

    Optional<RefreshToken> findByIdForUpdate(UUID tokenId);

    /** Ends a token because {@code replacedBy} takes over. */
    void rotate(UUID tokenId, UUID replacedBy, Instant revokedAt);

    void revoke(UUID tokenId, Instant revokedAt);

    /** Revokes every not-yet-revoked token of the user; returns rows revoked. */
    int revokeAllActiveForUser(UUID userId, Instant revokedAt);
}
