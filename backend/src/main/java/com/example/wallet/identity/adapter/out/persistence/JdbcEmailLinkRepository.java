package com.example.wallet.identity.adapter.out.persistence;

import com.example.wallet.identity.application.port.out.EmailLinkRepository;
import com.example.wallet.identity.domain.model.EmailLinkPurpose;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcEmailLinkRepository implements EmailLinkRepository {

    private final JdbcClient jdbcClient;

    public JdbcEmailLinkRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void insert(UUID userId, EmailLinkPurpose purpose, String tokenHash, Instant expiresAt) {
        jdbcClient
                .sql("""
                        INSERT INTO identity.email_links (user_id, purpose, token_hash, expires_at)
                        VALUES (:userId, :purpose, :tokenHash, :expiresAt)
                        """)
                .param("userId", userId)
                .param("purpose", purpose.name())
                .param("tokenHash", tokenHash)
                .param("expiresAt", utc(expiresAt))
                .update();
    }

    @Override
    public boolean wasIssuedSince(UUID userId, EmailLinkPurpose purpose, Instant since) {
        return jdbcClient
                .sql("""
                        SELECT EXISTS (
                            SELECT 1
                            FROM identity.email_links
                            WHERE user_id = :userId AND purpose = :purpose AND created_at > :since)
                        """)
                .param("userId", userId)
                .param("purpose", purpose.name())
                .param("since", utc(since))
                .query(Boolean.class)
                .single();
    }

    @Override
    public Optional<UUID> redeem(String tokenHash, EmailLinkPurpose purpose, Instant now) {
        // Check and use in one statement: a second call waits for the row lock and then finds used_at set.
        return jdbcClient
                .sql("""
                        UPDATE identity.email_links
                        SET used_at = :now
                        WHERE token_hash = :tokenHash
                          AND purpose = :purpose
                          AND used_at IS NULL
                          AND expires_at > :now
                        RETURNING user_id
                        """)
                .param("now", utc(now))
                .param("tokenHash", tokenHash)
                .param("purpose", purpose.name())
                .query(UUID.class)
                .optional();
    }

    @Override
    public void cancelOpen(UUID userId, EmailLinkPurpose purpose, Instant now) {
        jdbcClient
                .sql("""
                        UPDATE identity.email_links
                        SET used_at = :now
                        WHERE user_id = :userId AND purpose = :purpose AND used_at IS NULL
                        """)
                .param("now", utc(now))
                .param("userId", userId)
                .param("purpose", purpose.name())
                .update();
    }

    @Override
    public int deleteExpiredBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM identity.email_links
                        WHERE id IN (
                            SELECT id
                            FROM identity.email_links
                            WHERE expires_at < :cutoff
                            ORDER BY expires_at
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", utc(cutoff))
                .param("limit", limit)
                .update();
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
