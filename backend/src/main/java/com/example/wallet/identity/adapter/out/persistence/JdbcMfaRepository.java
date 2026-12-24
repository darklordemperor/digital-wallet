package com.example.wallet.identity.adapter.out.persistence;

import com.example.wallet.identity.application.port.out.MfaRepository;
import com.example.wallet.identity.domain.model.MfaChallenge;
import com.example.wallet.identity.domain.model.UserTotp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcMfaRepository implements MfaRepository {

    private final JdbcClient jdbcClient;

    public JdbcMfaRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<UserTotp> findTotp(UUID userId) {
        return jdbcClient
                .sql("SELECT user_id, secret_ciphertext, enabled_at, last_used_step FROM identity.user_totp"
                        + " WHERE user_id = :userId")
                .param("userId", userId)
                .query((rs, rowNum) -> {
                    OffsetDateTime enabledAt = rs.getObject("enabled_at", OffsetDateTime.class);
                    long lastStep = rs.getLong("last_used_step");
                    return new UserTotp(
                            rs.getObject("user_id", UUID.class),
                            rs.getString("secret_ciphertext"),
                            enabledAt == null ? null : enabledAt.toInstant(),
                            rs.wasNull() ? null : lastStep);
                })
                .optional();
    }

    @Override
    public void savePendingTotp(UUID userId, String secretCiphertext) {
        jdbcClient
                .sql("""
                        INSERT INTO identity.user_totp (user_id, secret_ciphertext)
                        VALUES (:userId, :secret)
                        ON CONFLICT (user_id) DO UPDATE
                        SET secret_ciphertext = EXCLUDED.secret_ciphertext, enabled_at = NULL, last_used_step = NULL,
                            created_at = NOW()
                        WHERE user_totp.enabled_at IS NULL
                        """)
                .param("userId", userId)
                .param("secret", secretCiphertext)
                .update();
    }

    @Override
    public void enableTotp(UUID userId, Instant enabledAt) {
        jdbcClient
                .sql("UPDATE identity.user_totp SET enabled_at = :enabledAt WHERE user_id = :userId")
                .param("userId", userId)
                .param("enabledAt", utc(enabledAt))
                .update();
    }

    @Override
    public void deleteTotp(UUID userId) {
        jdbcClient
                .sql("DELETE FROM identity.totp_recovery_codes WHERE user_id = :userId")
                .param("userId", userId)
                .update();
        jdbcClient
                .sql("DELETE FROM identity.user_totp WHERE user_id = :userId")
                .param("userId", userId)
                .update();
    }

    @Override
    public boolean markStepUsed(UUID userId, long step) {
        return jdbcClient
                        .sql("UPDATE identity.user_totp SET last_used_step = :step WHERE user_id = :userId"
                                + " AND (last_used_step IS NULL OR last_used_step < :step)")
                        .param("userId", userId)
                        .param("step", step)
                        .update()
                > 0;
    }

    @Override
    public void replaceRecoveryCodes(UUID userId, List<String> codeHashes) {
        jdbcClient
                .sql("DELETE FROM identity.totp_recovery_codes WHERE user_id = :userId")
                .param("userId", userId)
                .update();
        for (String hash : codeHashes) {
            jdbcClient
                    .sql("INSERT INTO identity.totp_recovery_codes (user_id, code_hash) VALUES (:userId, :hash)")
                    .param("userId", userId)
                    .param("hash", hash)
                    .update();
        }
    }

    @Override
    public boolean useRecoveryCode(UUID userId, String codeHash, Instant usedAt) {
        return jdbcClient
                        .sql("UPDATE identity.totp_recovery_codes SET used_at = :usedAt"
                                + " WHERE user_id = :userId AND code_hash = :hash AND used_at IS NULL")
                        .param("userId", userId)
                        .param("hash", codeHash)
                        .param("usedAt", utc(usedAt))
                        .update()
                > 0;
    }

    @Override
    public int countUnusedRecoveryCodes(UUID userId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM identity.totp_recovery_codes WHERE user_id = :userId AND used_at IS NULL")
                .param("userId", userId)
                .query(Integer.class)
                .single();
    }

    @Override
    public void insertChallenge(UUID userId, String tokenHash, Instant expiresAt) {
        jdbcClient
                .sql("INSERT INTO identity.mfa_challenges (user_id, token_hash, expires_at)"
                        + " VALUES (:userId, :hash, :expiresAt)")
                .param("userId", userId)
                .param("hash", tokenHash)
                .param("expiresAt", utc(expiresAt))
                .update();
    }

    @Override
    public Optional<MfaChallenge> findChallengeForUpdate(String tokenHash) {
        return jdbcClient
                .sql("SELECT id, user_id, expires_at, attempts, consumed_at FROM identity.mfa_challenges"
                        + " WHERE token_hash = :hash FOR UPDATE")
                .param("hash", tokenHash)
                .query((rs, rowNum) -> {
                    OffsetDateTime consumed = rs.getObject("consumed_at", OffsetDateTime.class);
                    return new MfaChallenge(
                            rs.getObject("id", UUID.class),
                            rs.getObject("user_id", UUID.class),
                            rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
                            rs.getInt("attempts"),
                            consumed == null ? null : consumed.toInstant());
                })
                .optional();
    }

    @Override
    public void incrementChallengeAttempts(UUID challengeId) {
        jdbcClient
                .sql("UPDATE identity.mfa_challenges SET attempts = attempts + 1 WHERE id = :id")
                .param("id", challengeId)
                .update();
    }

    @Override
    public void consumeChallenge(UUID challengeId, Instant consumedAt) {
        jdbcClient
                .sql("UPDATE identity.mfa_challenges SET consumed_at = :at WHERE id = :id")
                .param("id", challengeId)
                .param("at", utc(consumedAt))
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    // SKIP LOCKED: a challenge being verified right now (locked FOR UPDATE) is left for the next run.
    @Override
    public int deleteChallengesExpiredBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM identity.mfa_challenges
                        WHERE id IN (
                            SELECT id
                            FROM identity.mfa_challenges
                            WHERE expires_at < :cutoff
                            ORDER BY expires_at ASC
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", utc(cutoff))
                .param("limit", limit)
                .update();
    }
}
