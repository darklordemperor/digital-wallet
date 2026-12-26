package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.identity.application.usecase.PurgeMfaChallengesUseCase;
import com.example.wallet.identity.application.usecase.PurgeRefreshTokensUseCase;
import com.example.wallet.transfer.application.usecase.PurgeTransferOtpUseCase;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ExpiredDataCleanupIntegrationTest {

    @Autowired
    private PurgeTransferOtpUseCase purgeTransferOtpUseCase;

    @Autowired
    private PurgeRefreshTokensUseCase purgeRefreshTokensUseCase;

    @Autowired
    private PurgeMfaChallengesUseCase purgeMfaChallengesUseCase;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void shouldDeleteOnlyRowsPastGraceOrRetention() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        UUID userId = insertUser();

        UUID oldOtp = insertTransferOtp(userId, now.minus(Duration.ofDays(2)));
        UUID freshlyExpiredOtp = insertTransferOtp(userId, now.minus(Duration.ofHours(1)));
        UUID activeOtp = insertTransferOtp(userId, now.plus(Duration.ofMinutes(5)));
        UUID oldMfa = insertMfaChallenge(userId, now.minus(Duration.ofDays(3)));
        UUID activeMfa = insertMfaChallenge(userId, now.plus(Duration.ofMinutes(5)));

        UUID oldToken = insertRefreshToken(userId, now.minus(Duration.ofDays(2)));
        UUID activeToken = insertRefreshToken(userId, now.plus(Duration.ofMinutes(5)));

        assertThat(purgeRefreshTokensUseCase.run()).isGreaterThanOrEqualTo(1);
        assertThat(exists("identity.refresh_tokens", oldToken)).isFalse();
        assertThat(exists("identity.refresh_tokens", activeToken)).isTrue();
        assertThat(purgeTransferOtpUseCase.run()).isGreaterThanOrEqualTo(1);
        assertThat(purgeMfaChallengesUseCase.run()).isGreaterThanOrEqualTo(1);
        assertThat(exists("transfer.transfer_otp_challenges", oldOtp)).isFalse();
        // Within the 24h grace window: kept for support / debugging.
        assertThat(exists("transfer.transfer_otp_challenges", freshlyExpiredOtp))
                .isTrue();
        assertThat(exists("transfer.transfer_otp_challenges", activeOtp)).isTrue();
        assertThat(exists("identity.mfa_challenges", oldMfa)).isFalse();
        assertThat(exists("identity.mfa_challenges", activeMfa)).isTrue();
    }

    private UUID insertUser() {
        return jdbcClient
                .sql("""
                        INSERT INTO identity.users (email, password_hash, full_name)
                        VALUES (:email, 'x', 'Cleanup Test')
                        RETURNING id
                        """)
                .param("email", "cleanup-" + UUID.randomUUID() + "@test.local")
                .query(UUID.class)
                .single();
    }

    private UUID insertTransferOtp(UUID userId, OffsetDateTime expiresAt) {
        return jdbcClient
                .sql("""
                        INSERT INTO transfer.transfer_otp_challenges
                            (user_id, code_hash, fingerprint, reference, expires_at)
                        VALUES (:userId, :hash, :hash, 'ABCD1234', :expiresAt)
                        RETURNING id
                        """)
                .param("userId", userId)
                .param("hash", randomHash())
                .param("expiresAt", expiresAt)
                .query(UUID.class)
                .single();
    }

    private UUID insertMfaChallenge(UUID userId, OffsetDateTime expiresAt) {
        return jdbcClient
                .sql("""
                        INSERT INTO identity.mfa_challenges (user_id, token_hash, expires_at)
                        VALUES (:userId, :hash, :expiresAt)
                        RETURNING id
                        """)
                .param("userId", userId)
                .param("hash", randomHash())
                .param("expiresAt", expiresAt)
                .query(UUID.class)
                .single();
    }

    private UUID insertRefreshToken(UUID userId, OffsetDateTime expiresAt) {
        return jdbcClient
                .sql("""
                        INSERT INTO identity.refresh_tokens (user_id, token_hash, expires_at)
                        VALUES (:userId, :hash, :expiresAt)
                        RETURNING id
                        """)
                .param("userId", userId)
                .param("hash", randomHash())
                .param("expiresAt", expiresAt)
                .query(UUID.class)
                .single();
    }

    private boolean exists(String table, UUID id) {
        // Table names are fixed literals from this test, never user input.
        return jdbcClient
                        .sql("SELECT COUNT(*) FROM " + table + " WHERE id = :id")
                        .param("id", id)
                        .query(Long.class)
                        .single()
                > 0;
    }

    private static String randomHash() {
        return (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "");
    }
}
