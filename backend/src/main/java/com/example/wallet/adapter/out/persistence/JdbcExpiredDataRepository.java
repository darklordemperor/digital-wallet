package com.example.wallet.adapter.out.persistence;

import com.example.wallet.application.port.out.ExpiredDataRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcExpiredDataRepository implements ExpiredDataRepository {

    private final JdbcClient jdbcClient;

    public JdbcExpiredDataRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    // SKIP LOCKED: a challenge being verified right now (locked FOR UPDATE) is left for the next run.
    @Override
    public int deleteTransferOtpChallengesExpiredBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM transfer_otp_challenges
                        WHERE id IN (
                            SELECT id
                            FROM transfer_otp_challenges
                            WHERE expires_at < :cutoff
                            ORDER BY expires_at ASC
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", toUtc(cutoff))
                .param("limit", limit)
                .update();
    }

    @Override
    public int deleteMfaChallengesExpiredBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM mfa_challenges
                        WHERE id IN (
                            SELECT id
                            FROM mfa_challenges
                            WHERE expires_at < :cutoff
                            ORDER BY expires_at ASC
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", toUtc(cutoff))
                .param("limit", limit)
                .update();
    }

    @Override
    public int deleteMockEmailsCreatedBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM mock_emails
                        WHERE id IN (
                            SELECT id
                            FROM mock_emails
                            WHERE created_at < :cutoff
                            ORDER BY created_at ASC
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", toUtc(cutoff))
                .param("limit", limit)
                .update();
    }

    private static OffsetDateTime toUtc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
