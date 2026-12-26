package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.domain.model.IdleLimit;
import com.example.wallet.identity.domain.model.RefreshToken;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The devices a user is signed in on. Ending a session also ends its access tokens in this application at once. */
@Service
public class ManageSessionsUseCase {

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditTrail auditTrail;
    private final IdleLimit idleLimit;
    private final Clock clock;

    public ManageSessionsUseCase(
            RefreshTokenRepository refreshTokenRepository, AuditTrail auditTrail, IdleLimit idleLimit, Clock clock) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditTrail = auditTrail;
        this.idleLimit = idleLimit;
        this.clock = clock;
    }

    /** @param current the session that asked for the list */
    public record Session(UUID id, String userAgent, Instant startedAt, Instant lastActiveAt, boolean current) {}

    @Transactional(readOnly = true)
    public List<Session> list(AuthenticatedUser user) {
        Instant now = Instant.now(clock);
        return refreshTokenRepository.findActiveByUser(user.userId(), now).stream()
                // These can no longer renew their token.
                .filter(token -> !idleLimit.wasSilentTooLong(token.lastActiveAt(), now))
                .map(token -> toSession(token, user.sessionId()))
                .toList();
    }

    /** Ends one session of this user. The session of somebody else is "not found" too. */
    @Transactional
    public void end(AuthenticatedUser user, UUID sessionId, String requestId) {
        if (refreshTokenRepository.revokeSession(user.userId(), sessionId, Instant.now(clock)) == 0) {
            throw new ResourceNotFoundException("SESSION_NOT_FOUND", "This device is not signed in any more.");
        }
        auditTrail.record(new AuditLog(user.userId(), "SESSION_ENDED", "SESSION", sessionId, requestId, "{}"));
    }

    @Transactional
    public void endOthers(AuthenticatedUser user, String requestId) {
        int ended = refreshTokenRepository.revokeOtherSessions(user.userId(), user.sessionId(), Instant.now(clock));
        auditTrail.record(new AuditLog(
                user.userId(),
                "OTHER_SESSIONS_ENDED",
                "USER",
                user.userId(),
                requestId,
                "{\"revokedTokens\":" + ended + "}"));
    }

    private static Session toSession(RefreshToken token, UUID currentSessionId) {
        return new Session(
                token.sessionId(),
                token.userAgent(),
                token.sessionStartedAt(),
                token.lastActiveAt(),
                token.sessionId().equals(currentSessionId));
    }
}
