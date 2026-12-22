package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.InvalidRefreshTokenException;
import com.example.wallet.identity.domain.model.RefreshToken;
import com.example.wallet.identity.domain.model.User;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final AuditLogRepository auditLogRepository;
    private final Clock clock;

    public RefreshTokenUseCase(
            RefreshTokenRepository refreshTokenRepository,
            UserRepository userRepository,
            TokenService tokenService,
            AuditLogRepository auditLogRepository,
            Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.auditLogRepository = auditLogRepository;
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

        if (stored.isRevoked()) {
            // A rotated (revoked) token is being presented again: assume it was stolen and end every session.
            int revoked = refreshTokenRepository.revokeAllActiveForUser(stored.userId(), now);
            auditLogRepository.insert(new AuditLog(
                    stored.userId(),
                    "REFRESH_TOKEN_REUSE_DETECTED",
                    "REFRESH_TOKEN",
                    stored.id(),
                    requestId,
                    "{\"revokedTokens\":" + revoked + "}"));
            throw new InvalidRefreshTokenException();
        }
        if (stored.isExpired(now)) {
            throw new InvalidRefreshTokenException();
        }

        User user = userRepository.findById(stored.userId()).orElseThrow(InvalidRefreshTokenException::new);

        refreshTokenRepository.revoke(stored.id(), now);

        String newAccessToken = tokenService.generateAccessToken(user);
        String newRawRefreshToken = tokenService.generateRefreshToken();
        String newRefreshTokenHash = tokenService.hashRefreshToken(newRawRefreshToken);
        Instant newExpiresAt = now.plusSeconds(tokenService.refreshTokenTtlSeconds());
        refreshTokenRepository.insert(user.id(), newRefreshTokenHash, newExpiresAt);

        return new RefreshResult(newAccessToken, newRawRefreshToken, "Bearer", tokenService.accessTokenTtlSeconds());
    }
}
