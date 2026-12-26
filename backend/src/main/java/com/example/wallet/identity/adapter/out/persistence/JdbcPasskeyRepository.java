package com.example.wallet.identity.adapter.out.persistence;

import com.example.wallet.identity.application.port.out.PasskeyRepository;
import com.example.wallet.identity.domain.model.Passkey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcPasskeyRepository implements PasskeyRepository {

    private static final String SELECT = """
            SELECT id, user_id, credential_id, public_key, sign_count, backed_up, name, created_at, last_used_at
            FROM identity.passkeys
            """;

    private final JdbcClient jdbcClient;

    public JdbcPasskeyRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void insertChallenge(byte[] challenge, UUID userId, Instant expiresAt) {
        jdbcClient
                .sql("""
                        INSERT INTO identity.passkey_challenges (challenge, user_id, expires_at)
                        VALUES (:challenge, CAST(:userId AS uuid), :expiresAt)
                        """)
                .param("challenge", challenge)
                .param("userId", userId)
                .param("expiresAt", utc(expiresAt))
                .update();
    }

    @Override
    public boolean redeemChallenge(byte[] challenge, UUID userId, Instant now) {
        return jdbcClient
                        .sql("""
                                DELETE FROM identity.passkey_challenges
                                WHERE challenge = :challenge
                                  AND user_id IS NOT DISTINCT FROM CAST(:userId AS uuid)
                                  AND expires_at > :now
                                """)
                        .param("challenge", challenge)
                        .param("userId", userId)
                        .param("now", utc(now))
                        .update()
                == 1;
    }

    @Override
    public int deleteChallengesExpiredBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM identity.passkey_challenges
                        WHERE challenge IN (
                            SELECT challenge FROM identity.passkey_challenges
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

    @Override
    public boolean insert(
            UUID userId, byte[] credentialId, byte[] publicKey, long signCount, boolean backedUp, String name) {
        return jdbcClient
                        .sql("""
                                INSERT INTO identity.passkeys
                                    (user_id, credential_id, public_key, sign_count, backed_up, name)
                                VALUES (:userId, :credentialId, :publicKey, :signCount, :backedUp, :name)
                                ON CONFLICT (credential_id) DO NOTHING
                                """)
                        .param("userId", userId)
                        .param("credentialId", credentialId)
                        .param("publicKey", publicKey)
                        .param("signCount", signCount)
                        .param("backedUp", backedUp)
                        .param("name", name)
                        .update()
                == 1;
    }

    @Override
    public Optional<Passkey> findForUpdate(byte[] credentialId) {
        return jdbcClient
                .sql(SELECT + " WHERE credential_id = :credentialId FOR UPDATE")
                .param("credentialId", credentialId)
                .query(JdbcPasskeyRepository::map)
                .optional();
    }

    @Override
    public List<Passkey> findByUser(UUID userId) {
        return jdbcClient
                .sql(SELECT + " WHERE user_id = :userId ORDER BY created_at")
                .param("userId", userId)
                .query(JdbcPasskeyRepository::map)
                .list();
    }

    @Override
    public void markUsed(UUID id, long signCount, boolean backedUp, Instant at) {
        jdbcClient
                .sql("""
                        UPDATE identity.passkeys
                        SET sign_count = :signCount, backed_up = :backedUp, last_used_at = :at WHERE id = :id
                        """)
                .param("signCount", signCount)
                .param("backedUp", backedUp)
                .param("at", utc(at))
                .param("id", id)
                .update();
    }

    @Override
    public boolean delete(UUID id, UUID userId) {
        return jdbcClient
                        .sql("DELETE FROM identity.passkeys WHERE id = :id AND user_id = :userId")
                        .param("id", id)
                        .param("userId", userId)
                        .update()
                == 1;
    }

    private static Passkey map(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime lastUsed = rs.getObject("last_used_at", OffsetDateTime.class);
        return new Passkey(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getBytes("credential_id"),
                rs.getBytes("public_key"),
                rs.getLong("sign_count"),
                rs.getBoolean("backed_up"),
                rs.getString("name"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                lastUsed == null ? null : lastUsed.toInstant());
    }

    private static OffsetDateTime utc(Instant instant) {
        return OffsetDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
