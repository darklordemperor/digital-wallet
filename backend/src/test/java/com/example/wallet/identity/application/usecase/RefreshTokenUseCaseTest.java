package com.example.wallet.identity.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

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
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RefreshTokenUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-18T00:00:00Z");
    private static final Instant STARTED = NOW.minusSeconds(7200);
    private static final Duration IDLE = Duration.ofMinutes(15);
    private static final Duration NOT_IDLE = Duration.ZERO;
    private static final UUID SESSION = UUID.randomUUID();

    private final RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final AuditTrail auditLogs = mock(AuditTrail.class);
    private final UUID userId = UUID.randomUUID();

    private RefreshTokenUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new RefreshTokenUseCase(
                refreshTokens, users, tokenService, auditLogs, new IdleLimit(IDLE), Clock.fixed(NOW, ZoneOffset.UTC));
        given(tokenService.hashRefreshToken("raw")).willReturn("hash");
        given(tokenService.refreshTokenExpiry(STARTED, NOW)).willReturn(NOW.plusSeconds(3600));
    }

    @Test
    void validTokenShouldBeRotated() {
        RefreshToken stored = token(null, NOW.plusSeconds(60));
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(stored));
        RefreshToken replacement = givenRotationWorks();

        RefreshResult result = useCase.execute("raw", NOT_IDLE, "req-1");

        assertThat(result.accessToken()).isEqualTo("access");
        assertThat(result.refreshToken()).isEqualTo("new-raw");
        then(refreshTokens).should().rotate(stored.id(), replacement.id(), NOW);
        then(refreshTokens).should().insert(renewal(NOW));
        then(refreshTokens).should(never()).revokeAllActiveForUser(any(), any());
    }

    @Test
    void justRotatedTokenShouldContinueTheSession() {
        // Two reloads in a row: first -> second -> current, and the browser still has the first one.
        RefreshToken current = token(null, NOW.plusSeconds(60));
        RefreshToken second = rotated(NOW.minusSeconds(1), current.id());
        RefreshToken first = rotated(NOW.minus(RefreshTokenUseCase.ROTATION_GRACE), second.id());
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(first));
        given(refreshTokens.findByIdForUpdate(second.id())).willReturn(Optional.of(second));
        given(refreshTokens.findByIdForUpdate(current.id())).willReturn(Optional.of(current));
        RefreshToken replacement = givenRotationWorks();

        assertThat(useCase.execute("raw", NOT_IDLE, "req-1").refreshToken()).isEqualTo("new-raw");

        then(refreshTokens).should().rotate(current.id(), replacement.id(), NOW);
        then(refreshTokens).should(never()).revokeAllActiveForUser(any(), any());
    }

    @Test
    void rotatedTokenShouldCountAsStolenAfterTheGracePeriod() {
        RefreshToken late =
                rotated(NOW.minus(RefreshTokenUseCase.ROTATION_GRACE).minusMillis(1), UUID.randomUUID());
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(late));
        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, "req-1"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should().revokeAllActiveForUser(userId, NOW);
        then(tokenService).should(never()).generateAccessToken(any(), any());
    }

    @Test
    void reusedTokenShouldRevokeAllSessionsAndAudit() {
        RefreshToken stored = rotated(NOW.minusSeconds(60), UUID.randomUUID());
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(stored));
        given(refreshTokens.revokeAllActiveForUser(userId, NOW)).willReturn(2);

        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, "req-1"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should().revokeAllActiveForUser(userId, NOW);
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        then(auditLogs).should().record(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("REFRESH_TOKEN_REUSE_DETECTED");
        assertThat(audit.getValue().metadataJson()).isEqualTo("{\"revokedTokens\":2}");
        then(tokenService).should(never()).generateAccessToken(any(), any());
    }

    @Test
    void endedSessionShouldBeRefusedWithoutTouchingTheOthers() {
        // Signed out from another device. This one still asks, directly or with the token before the last one.
        RefreshToken signedOut = token(NOW.minusSeconds(1), NOW.plusSeconds(60));
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(signedOut));
        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, "req-1"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        given(refreshTokens.findByTokenHashForUpdate("hash"))
                .willReturn(Optional.of(rotated(NOW.minusSeconds(2), signedOut.id())));
        given(refreshTokens.findByIdForUpdate(signedOut.id())).willReturn(Optional.of(signedOut));
        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, "req-1"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should(never()).revokeAllActiveForUser(any(), any());
        then(refreshTokens).should(never()).insert(any());
        then(auditLogs).should(never()).record(any());
    }

    @Test
    void idleTimeFromThePageShouldBeKept() {
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(token(null, NOW.plusSeconds(60))));
        givenRotationWorks();

        useCase.execute("raw", Duration.ofMinutes(4), "req-1");

        then(refreshTokens).should().insert(renewal(NOW.minusSeconds(240)));
    }

    @Test
    void idleSessionShouldEndForGood() {
        // The last known activity is ten minutes ago, so the page must report more than the limit and the server
        // must have heard nothing for as long.
        RefreshToken stored = new RefreshToken(
                UUID.randomUUID(),
                userId,
                "hash",
                NOW.plusSeconds(60),
                null,
                STARTED,
                null,
                SESSION,
                STARTED,
                NOW.minus(IDLE).minusSeconds(1),
                "Browser");
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(stored));

        assertThatThrownBy(() -> useCase.execute("raw", Duration.ofMinutes(16), "req-1"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should().revoke(stored.id(), NOW);
        then(refreshTokens).should(never()).insert(any());
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        then(auditLogs).should().record(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("SESSION_IDLE_ENDED");
    }

    @Test
    void silentSessionShouldEndEvenIfThePageSaysTheUserIsThere() {
        RefreshToken stored = new RefreshToken(
                UUID.randomUUID(),
                userId,
                "hash",
                NOW.plusSeconds(60),
                null,
                STARTED,
                null,
                SESSION,
                STARTED,
                NOW.minus(IDLE).minus(IDLE).minusSeconds(1),
                "Browser");
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(stored));

        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, "req-1"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should().revoke(stored.id(), NOW);
    }

    @Test
    void expiredTokenShouldBeRejectedWithoutRevokingOtherSessions() {
        // Expiring exactly now counts as expired. The user exists, so only the expiry check can reject it.
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(token(null, NOW)));
        given(users.findById(userId))
                .willReturn(Optional.of(new User(userId, "a@example.com", "x", "A", "USER", NOW, NOW)));

        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, null))
                .isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should(never()).rotate(any(), any(), any());
        then(tokenService).should(never()).generateAccessToken(any(), any());
        then(refreshTokens).should(never()).revokeAllActiveForUser(any(), any());
        then(auditLogs).should(never()).record(any());
    }

    @Test
    void sessionShouldEndAfterItsLongestTimeEvenIfTheTokenIsStillValid() {
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(token(null, NOW.plusSeconds(60))));
        given(tokenService.refreshTokenExpiry(STARTED, NOW)).willReturn(NOW);

        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, null))
                .isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should(never()).rotate(any(), any(), any());
        then(refreshTokens).should(never()).revokeAllActiveForUser(any(), any());
    }

    @Test
    void unknownTokenShouldBeRejected() {
        given(refreshTokens.findByTokenHashForUpdate(anyString())).willReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute("raw", NOT_IDLE, null))
                .isInstanceOf(InvalidRefreshTokenException.class);
        then(refreshTokens).should(never()).rotate(any(), any(), eq(NOW));
    }

    private NewRefreshToken renewal(Instant lastActiveAt) {
        return new NewRefreshToken(
                userId, "new-hash", NOW.plusSeconds(3600), SESSION, STARTED, lastActiveAt, "Browser");
    }

    private RefreshToken token(Instant revokedAt, Instant expiresAt) {
        return new RefreshToken(
                UUID.randomUUID(),
                userId,
                "hash",
                expiresAt,
                revokedAt,
                NOW.minusSeconds(600),
                null,
                SESSION,
                STARTED,
                NOW.minusSeconds(600),
                "Browser");
    }

    private RefreshToken rotated(Instant rotatedAt, UUID replacedBy) {
        return new RefreshToken(
                UUID.randomUUID(),
                userId,
                "hash",
                NOW.plusSeconds(60),
                rotatedAt,
                NOW.minusSeconds(600),
                replacedBy,
                SESSION,
                STARTED,
                NOW.minusSeconds(600),
                "Browser");
    }

    private RefreshToken givenRotationWorks() {
        given(users.findById(userId))
                .willReturn(Optional.of(new User(userId, "a@example.com", "x", "A", "USER", NOW, NOW)));
        given(tokenService.generateAccessToken(any(), eq(SESSION))).willReturn("access");
        given(tokenService.generateRefreshToken()).willReturn("new-raw");
        given(tokenService.hashRefreshToken("new-raw")).willReturn("new-hash");
        given(tokenService.accessTokenTtlSeconds()).willReturn(900L);
        RefreshToken replacement = token(null, NOW.plusSeconds(3600));
        given(refreshTokens.insert(any())).willReturn(replacement);
        return replacement;
    }
}
