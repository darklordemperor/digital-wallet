package com.example.wallet.identity.application.port.out;

import com.example.wallet.identity.domain.model.NewRefreshToken;
import com.example.wallet.identity.domain.model.RefreshToken;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {

    RefreshToken insert(NewRefreshToken token);

    Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

    Optional<RefreshToken> findByIdForUpdate(UUID tokenId);

    /** Ends a token because {@code replacedBy} takes over. */
    void rotate(UUID tokenId, UUID replacedBy, Instant revokedAt);

    void revoke(UUID tokenId, Instant revokedAt);

    /** Revokes every not-yet-revoked token of the user; returns rows revoked. */
    int revokeAllActiveForUser(UUID userId, Instant revokedAt);

    /** The valid token of each session, the last active session first. */
    List<RefreshToken> findActiveByUser(UUID userId, Instant now);

    boolean isSessionActive(UUID sessionId, Instant now);

    /** Returns 0 if this user has no such session (any more). */
    int revokeSession(UUID userId, UUID sessionId, Instant revokedAt);

    /** Revokes all sessions of the user but one; all if {@code keptSessionId} is null. */
    int revokeOtherSessions(UUID userId, UUID keptSessionId, Instant revokedAt);

    int deleteExpiredBefore(Instant cutoff, int limit);
}
