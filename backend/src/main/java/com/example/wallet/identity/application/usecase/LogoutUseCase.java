package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.application.port.out.TokenService;
import com.example.wallet.identity.domain.model.RefreshToken;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Revokes the presented refresh token. Idempotent: unknown or already-revoked tokens are ignored, so the
 * endpoint never reveals whether a token exists.
 */
@Service
public class LogoutUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final TokenService tokenService;
    private final Clock clock;

    public LogoutUseCase(
            RefreshTokenRepository refreshTokenRepository,
            AuditLogRepository auditLogRepository,
            TokenService tokenService,
            Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Transactional
    public void execute(String rawRefreshToken, String requestId) {
        String tokenHash = tokenService.hashRefreshToken(rawRefreshToken);
        Optional<RefreshToken> stored = refreshTokenRepository.findByTokenHashForUpdate(tokenHash);
        if (stored.isEmpty() || stored.get().isRevoked()) {
            return;
        }
        RefreshToken token = stored.get();
        refreshTokenRepository.revoke(token.id(), Instant.now(clock));
        auditLogRepository.insert(
                new AuditLog(token.userId(), "USER_LOGGED_OUT", "REFRESH_TOKEN", token.id(), requestId, "{}"));
    }
}
