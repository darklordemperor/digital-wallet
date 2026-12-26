package com.example.wallet.identity.adapter.out.persistence;

import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.domain.model.NewRefreshToken;
import com.example.wallet.identity.domain.model.RefreshToken;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcRefreshTokenRepository implements RefreshTokenRepository {

    private final JdbcClient jdbcClient;

    public JdbcRefreshTokenRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public RefreshToken insert(NewRefreshToken token) {
        return jdbcClient
                .sql("""
                        INSERT INTO identity.refresh_tokens (
                            user_id, token_hash, expires_at, session_id, session_started_at, last_active_at,
                            user_agent)
                        VALUES (
                            :userId, :tokenHash, :expiresAt, :sessionId, :sessionStartedAt, :lastActiveAt,
                            :userAgent)
                        RETURNING id, user_id, token_hash, expires_at, revoked_at, created_at, replaced_by,
                            session_id, session_started_at, last_active_at, user_agent
                        """)
                .param("userId", token.userId())
                .param("tokenHash", token.tokenHash())
                .param("expiresAt", utc(token.expiresAt()))
                .param("sessionId", token.sessionId())
                .param("sessionStartedAt", utc(token.sessionStartedAt()))
                .param("lastActiveAt", utc(token.lastActiveAt()))
                .param("userAgent", token.userAgent(), Types.VARCHAR)
                .query(this::mapRefreshToken)
                .single();
    }

    @Override
    public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, token_hash, expires_at, revoked_at, created_at, replaced_by,
                            session_id, session_started_at, last_active_at, user_agent
                        FROM identity.refresh_tokens
                        WHERE token_hash = :tokenHash
                        FOR UPDATE
                        """)
                .param("tokenHash", tokenHash)
                .query(this::mapRefreshToken)
                .optional();
    }

    @Override
    public Optional<RefreshToken> findByIdForUpdate(UUID tokenId) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, token_hash, expires_at, revoked_at, created_at, replaced_by,
                            session_id, session_started_at, last_active_at, user_agent
                        FROM identity.refresh_tokens
                        WHERE id = :id
                        FOR UPDATE
                        """)
                .param("id", tokenId)
                .query(this::mapRefreshToken)
                .optional();
    }

    @Override
    public void rotate(UUID tokenId, UUID replacedBy, Instant revokedAt) {
        jdbcClient
                .sql("""
                        UPDATE identity.refresh_tokens
                        SET revoked_at = :revokedAt, replaced_by = :replacedBy
                        WHERE id = :id
                        """)
                .param("revokedAt", utc(revokedAt))
                .param("replacedBy", replacedBy)
                .param("id", tokenId)
                .update();
    }

    @Override
    public void revoke(UUID tokenId, Instant revokedAt) {
        jdbcClient
                .sql("""
                        UPDATE identity.refresh_tokens
                        SET revoked_at = :revokedAt
                        WHERE id = :id
                        """)
                .param("revokedAt", utc(revokedAt))
                .param("id", tokenId)
                .update();
    }

    @Override
    public int revokeAllActiveForUser(UUID userId, Instant revokedAt) {
        return jdbcClient
                .sql("""
                        UPDATE identity.refresh_tokens
                        SET revoked_at = :revokedAt
                        WHERE user_id = :userId
                          AND revoked_at IS NULL
                        """)
                .param("revokedAt", utc(revokedAt))
                .param("userId", userId)
                .update();
    }

    @Override
    public List<RefreshToken> findActiveByUser(UUID userId, Instant now) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, token_hash, expires_at, revoked_at, created_at, replaced_by,
                            session_id, session_started_at, last_active_at, user_agent
                        FROM identity.refresh_tokens
                        WHERE user_id = :userId AND revoked_at IS NULL AND expires_at > :now
                        ORDER BY last_active_at DESC, id
                        """)
                .param("userId", userId)
                .param("now", utc(now))
                .query(this::mapRefreshToken)
                .list();
    }

    @Override
    public boolean isSessionActive(UUID sessionId, Instant now) {
        return jdbcClient
                .sql("""
                        SELECT EXISTS (
                            SELECT 1
                            FROM identity.refresh_tokens
                            WHERE session_id = :sessionId AND revoked_at IS NULL AND expires_at > :now)
                        """)
                .param("sessionId", sessionId)
                .param("now", utc(now))
                .query(Boolean.class)
                .single();
    }

    @Override
    public int revokeSession(UUID userId, UUID sessionId, Instant revokedAt) {
        return jdbcClient
                .sql("""
                        UPDATE identity.refresh_tokens
                        SET revoked_at = :revokedAt
                        WHERE session_id = :sessionId AND user_id = :userId AND revoked_at IS NULL
                        """)
                .param("revokedAt", utc(revokedAt))
                .param("sessionId", sessionId)
                .param("userId", userId)
                .update();
    }

    @Override
    public int revokeOtherSessions(UUID userId, UUID keptSessionId, Instant revokedAt) {
        return jdbcClient
                .sql("""
                        UPDATE identity.refresh_tokens
                        SET revoked_at = :revokedAt
                        WHERE user_id = :userId
                          AND revoked_at IS NULL
                          AND session_id IS DISTINCT FROM CAST(:kept AS uuid)
                        """)
                .param("revokedAt", utc(revokedAt))
                .param("userId", userId)
                .param("kept", keptSessionId, Types.OTHER)
                .update();
    }

    @Override
    public int deleteExpiredBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM identity.refresh_tokens
                        WHERE id IN (
                            SELECT id
                            FROM identity.refresh_tokens
                            WHERE expires_at < :cutoff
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

    private RefreshToken mapRefreshToken(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime revokedAt = rs.getObject("revoked_at", OffsetDateTime.class);
        return new RefreshToken(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("token_hash"),
                rs.getObject("expires_at", OffsetDateTime.class).toInstant(),
                revokedAt != null ? revokedAt.toInstant() : null,
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("replaced_by", UUID.class),
                rs.getObject("session_id", UUID.class),
                rs.getObject("session_started_at", OffsetDateTime.class).toInstant(),
                rs.getObject("last_active_at", OffsetDateTime.class).toInstant(),
                rs.getString("user_agent"));
    }
}
