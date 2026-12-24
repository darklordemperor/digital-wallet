package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.InvalidRefreshTokenException;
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
    private final Clock clock;

    public RefreshTokenUseCase(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            TokenService tokenService,
            AuditTrail auditTrail,
            Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.auditTrail = auditTrail;
        this.clock = clock;
    }

    // noRollbackFor: on reuse detection the family revocation and audit row must commit even though we answer 401.
    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public RefreshResult execute(String rawRefreshToken, String requestId) {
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
        if (stored.isRevoked()) {
            // A rotated (revoked) token is being presented again: assume it was stolen and end every session.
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
        Instant newExpiresAt = tokenService.refreshTokenExpiry(stored.sessionStartedAt(), now);
        // The second check is for a session that began before the limit was introduced or made shorter.
        if (stored.isExpired(now) || !newExpiresAt.isAfter(now)) {
            throw new InvalidRefreshTokenException();
        }

        User user = userRepository.findById(stored.userId()).orElseThrow(InvalidRefreshTokenException::new);

        String newAccessToken = tokenService.generateAccessToken(user);
        String newRawRefreshToken = tokenService.generateRefreshToken();
        String newRefreshTokenHash = tokenService.hashRefreshToken(newRawRefreshToken);
        RefreshToken replacement =
                refreshTokenRepository.insert(user.id(), newRefreshTokenHash, newExpiresAt, stored.sessionStartedAt());
        refreshTokenRepository.rotate(stored.id(), replacement.id(), now);

        return new RefreshResult(newAccessToken, newRawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds());
    }
}
