package com.example.wallet.identity.adapter.out.persistence;

import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.identity.domain.model.RefreshToken;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
    public RefreshToken insert(UUID userId, String tokenHash, Instant expiresAt, Instant sessionStartedAt) {
        return jdbcClient
                .sql("""
                        INSERT INTO identity.refresh_tokens (user_id, token_hash, expires_at, session_started_at)
                        VALUES (:userId, :tokenHash, :expiresAt, :sessionStartedAt)
                        RETURNING id, user_id, token_hash, expires_at, revoked_at, created_at, replaced_by,
                            session_started_at
                        """)
                .param("userId", userId)
                .param("tokenHash", tokenHash)
                .param("expiresAt", OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
                .param("sessionStartedAt", OffsetDateTime.ofInstant(sessionStartedAt, ZoneOffset.UTC))
                .query(this::mapRefreshToken)
                .single();
    }

    @Override
    public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
        return jdbcClient
                .sql("""
                        SELECT id, user_id, token_hash, expires_at, revoked_at, created_at, replaced_by,
                            session_started_at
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
                            session_started_at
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
                .param("revokedAt", OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC))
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
                .param("revokedAt", OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC))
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
                .param("revokedAt", OffsetDateTime.ofInstant(revokedAt, ZoneOffset.UTC))
                .param("userId", userId)
                .update();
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
                rs.getObject("session_started_at", OffsetDateTime.class).toInstant());
    }
}
