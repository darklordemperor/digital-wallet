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
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RefreshTokenUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-18T00:00:00Z");

    private final RefreshTokenRepository refreshTokens = mock(RefreshTokenRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final TokenService tokenService = mock(TokenService.class);
    private final AuditLogRepository auditLogs = mock(AuditLogRepository.class);
    private final UUID userId = UUID.randomUUID();

    private RefreshTokenUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new RefreshTokenUseCase(
                refreshTokens, users, tokenService, auditLogs, Clock.fixed(NOW, ZoneOffset.UTC));
        given(tokenService.hashRefreshToken("raw")).willReturn("hash");
    }

    @Test
    void validTokenShouldBeRotated() {
        RefreshToken stored = token(null, NOW.plusSeconds(60));
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(stored));
        given(users.findById(userId))
                .willReturn(Optional.of(new User(userId, "a@example.com", "x", "A", "USER", NOW, NOW)));
        given(tokenService.generateAccessToken(any())).willReturn("access");
        given(tokenService.generateRefreshToken()).willReturn("new-raw");
        given(tokenService.hashRefreshToken("new-raw")).willReturn("new-hash");
        given(tokenService.refreshTokenTtlSeconds()).willReturn(3600L);
        given(tokenService.accessTokenTtlSeconds()).willReturn(900L);

        RefreshResult result = useCase.execute("raw", "req-1");

        assertThat(result.accessToken()).isEqualTo("access");
        assertThat(result.refreshToken()).isEqualTo("new-raw");
        then(refreshTokens).should().revoke(stored.id(), NOW);
        then(refreshTokens).should().insert(userId, "new-hash", NOW.plusSeconds(3600));
        then(refreshTokens).should(never()).revokeAllActiveForUser(any(), any());
    }

    @Test
    void reusedTokenShouldRevokeAllSessionsAndAudit() {
        RefreshToken stored = token(NOW.minusSeconds(5), NOW.plusSeconds(60));
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(stored));
        given(refreshTokens.revokeAllActiveForUser(userId, NOW)).willReturn(2);

        assertThatThrownBy(() -> useCase.execute("raw", "req-1")).isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should().revokeAllActiveForUser(userId, NOW);
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        then(auditLogs).should().insert(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("REFRESH_TOKEN_REUSE_DETECTED");
        assertThat(audit.getValue().metadataJson()).isEqualTo("{\"revokedTokens\":2}");
        then(tokenService).should(never()).generateAccessToken(any());
    }

    @Test
    void expiredTokenShouldBeRejectedWithoutRevokingOtherSessions() {
        // Expiring exactly now counts as expired. The user exists, so only the expiry check can reject it.
        given(refreshTokens.findByTokenHashForUpdate("hash")).willReturn(Optional.of(token(null, NOW)));
        given(users.findById(userId))
                .willReturn(Optional.of(new User(userId, "a@example.com", "x", "A", "USER", NOW, NOW)));

        assertThatThrownBy(() -> useCase.execute("raw", null)).isInstanceOf(InvalidRefreshTokenException.class);

        then(refreshTokens).should(never()).revoke(any(), any());
        then(tokenService).should(never()).generateAccessToken(any());
        then(refreshTokens).should(never()).revokeAllActiveForUser(any(), any());
        then(auditLogs).should(never()).insert(any());
    }

    @Test
    void unknownTokenShouldBeRejected() {
        given(refreshTokens.findByTokenHashForUpdate(anyString())).willReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute("raw", null)).isInstanceOf(InvalidRefreshTokenException.class);
        then(refreshTokens).should(never()).revoke(any(), eq(NOW));
    }

    private RefreshToken token(Instant revokedAt, Instant expiresAt) {
        return new RefreshToken(UUID.randomUUID(), userId, "hash", expiresAt, revokedAt, NOW.minusSeconds(600));
    }
}
