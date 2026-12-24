package com.example.wallet.transfer.adapter.out.persistence;

import com.example.wallet.transfer.application.port.out.TransferOtpRepository;
import com.example.wallet.transfer.domain.model.TransferOtpChallenge;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcTransferOtpRepository implements TransferOtpRepository {

    private final JdbcClient jdbcClient;

    public JdbcTransferOtpRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public UUID newId() {
        return jdbcClient.sql("SELECT uuidv7()").query(UUID.class).single();
    }

    @Override
    public void insert(UUID id, UUID userId, String codeHash, String fingerprint, String reference, Instant expiresAt) {
        jdbcClient
                .sql("""
                        INSERT INTO transfer.transfer_otp_challenges
                            (id, user_id, code_hash, fingerprint, reference, expires_at)
                        VALUES (:id, :userId, :codeHash, :fingerprint, :reference, :expiresAt)
                        """)
                .param("id", id)
                .param("userId", userId)
                .param("codeHash", codeHash)
                .param("fingerprint", fingerprint)
                .param("reference", reference)
                .param("expiresAt", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
                .update();
    }

    @Override
    public Optional<TransferOtpChallenge> findForUpdate(UUID id, UUID userId) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, code_hash, fingerprint, reference, expires_at, attempts, consumed_at
                        FROM transfer.transfer_otp_challenges
                        WHERE id = :id AND user_id = :userId
                        FOR UPDATE
                        """)
                .param("id", id)
                .param("userId", userId)
                .query((rs, rowNum) -> {
                    OffsetDateTime consumed = rs.getObject("consumed_at", OffsetDateTime.class);
                    return new TransferOtpChallenge(
                            rs.getObject("id", UUID.class),
                            rs.getObject("user_id", UUID.class),
                            rs.getString("code_hash"),
                            rs.getString("fingerprint"),
                            rs.getString("reference"),
                            rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
                            rs.getInt("attempts"),
                            consumed == null ? null : consumed.toInstant());
                })
                .optional();
    }

    @Override
    public void incrementAttempts(UUID id) {
        jdbcClient
                .sql("UPDATE transfer.transfer_otp_challenges SET attempts = attempts + 1 WHERE id = :id")
                .param("id", id)
                .update();
    }

    @Override
    public void consume(UUID id, Instant at) {
        jdbcClient
                .sql("UPDATE transfer.transfer_otp_challenges SET consumed_at = :at WHERE id = :id")
                .param("id", id)
                .param("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                .update();
    }

    // SKIP LOCKED: a challenge being verified right now (locked FOR UPDATE) is left for the next run.
    @Override
    public int deleteExpiredBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM transfer.transfer_otp_challenges
                        WHERE id IN (
                            SELECT id
                            FROM transfer.transfer_otp_challenges
                            WHERE expires_at < :cutoff
                            ORDER BY expires_at ASC
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC))
                .param("limit", limit)
                .update();
    }
}
