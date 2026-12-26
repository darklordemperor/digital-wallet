package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.InvalidRefreshTokenException;
import com.example.wallet.identity.domain.model.IdleLimit;
import com.example.wallet.identity.domain.model.NewRefreshToken;
import com.example.wallet.identity.domain.model.RefreshToken;
import com.example.wallet.identity.domain.model.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenUseCase {

    /**
     * A reload can cancel a refresh after this side rotated the token, so the browser comes back with the old one. For
     * this long that is not treated as theft. The cost: a thief who is this quick gets in too.
     */
    static final Duration ROTATION_GRACE = Duration.ofSeconds(10);

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final AuditTrail auditTrail;
    private final IdleLimit idleLimit;
    private final Clock clock;

    public RefreshTokenUseCase(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            TokenService tokenService,
            AuditTrail auditTrail,
            IdleLimit idleLimit,
            Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.auditTrail = auditTrail;
        this.idleLimit = idleLimit;
        this.clock = clock;
    }

    /** @param idle how long the page says the user has done nothing; see {@link IdleLimit} */
    // noRollbackFor: on reuse detection and for an idle session, the revocation and its audit row must commit although
    // we answer 401.
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public RefreshResult execute(String rawRefreshToken, Duration idle, String requestId) {
        Instant now = Instant.now(clock);
        String tokenHash = tokenService.hashRefreshToken(rawRefreshToken);

        RefreshToken stored = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(InvalidRefreshTokenException::new);

        while (stored.wasRotatedSince(now.minus(ROTATION_GRACE))) {
            stored = refreshTokenRepository
                    .findByIdForUpdate(stored.replacedBy())
                    .orElseThrow(InvalidRefreshTokenException::new);
        }
        if (stored.wasRotated()) {
            // A rotated token is being presented again: assume it was stolen and end every session.
            int revoked = refreshTokenRepository.revokeAllActiveForUser(stored.userId(), now);
            auditTrail.record(new AuditLog(
                    stored.userId(),
                    "REFRESH_TOKEN_REUSE_DETECTED",
                    "REFRESH_TOKEN",
                    stored.id(),
                    requestId,
                    "{\"revokedTokens\":" + revoked + "}"));
            throw new InvalidRefreshTokenException();
        }
        // Signed out here or from another device, or the password was changed. That device may still ask: no theft.
        if (stored.isRevoked()) {
            throw new InvalidRefreshTokenException();
        }
        Instant newExpiresAt = tokenService.refreshTokenExpiry(stored.sessionStartedAt(), now);
        // The second check is for a session that began before the limit was introduced or made shorter.
        if (stored.isExpired(now) || !newExpiresAt.isAfter(now)) {
            throw new InvalidRefreshTokenException();
        }

        Instant lastActiveAt = idleLimit.lastActive(stored.lastActiveAt(), idle, now);
        if (idleLimit.isOver(lastActiveAt, now) || idleLimit.wasSilentTooLong(stored.lastActiveAt(), now)) {
            // Ended for good: a later call cannot claim that the user is back.
            refreshTokenRepository.revoke(stored.id(), now);
            auditTrail.record(new AuditLog(
                    stored.userId(), "SESSION_IDLE_ENDED", "SESSION", stored.sessionId(), requestId, "{}"));
            throw new InvalidRefreshTokenException();
        }

        User user = userRepository.findById(stored.userId()).orElseThrow(InvalidRefreshTokenException::new);

        String newAccessToken = tokenService.generateAccessToken(user, stored.sessionId());
        String newRawRefreshToken = tokenService.generateRefreshToken();
        String newRefreshTokenHash = tokenService.hashRefreshToken(newRawRefreshToken);
        RefreshToken replacement = refreshTokenRepository.insert(new NewRefreshToken(
                user.id(),
                newRefreshTokenHash,
                newExpiresAt,
                stored.sessionId(),
                stored.sessionStartedAt(),
                lastActiveAt,
                stored.userAgent()));
        refreshTokenRepository.rotate(stored.id(), replacement.id(), now);

        return new RefreshResult(newAccessToken, newRawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds());
    }
}
