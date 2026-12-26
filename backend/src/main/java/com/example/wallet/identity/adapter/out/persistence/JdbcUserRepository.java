package com.example.wallet.identity.adapter.out.persistence;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.EmailAlreadyExistsException;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.identity.domain.model.UserProfile;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcUserRepository implements UserRepository {

    private final JdbcClient jdbcClient;

    public JdbcUserRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<User> findByEmail(String normalizedEmail) {
        return jdbcClient
                .sql("""
                        SELECT id, email, password_hash, full_name, role, created_at, updated_at
                        FROM identity.users
                        WHERE email = :email
                        """)
                .param("email", normalizedEmail)
                .query(this::mapUser)
                .optional();
    }

    @Override
    public Optional<User> findById(UUID id) {
        return jdbcClient.sql("""
                        SELECT id, email, password_hash, full_name, role, created_at, updated_at
                        FROM identity.users
                        WHERE id = :id
                        """).param("id", id).query(this::mapUser).optional();
    }

    @Override
    public List<User> findByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql("""
                        SELECT id, email, password_hash, full_name, role, created_at, updated_at
                        FROM identity.users
                        WHERE id IN (:ids)
                        """).param("ids", ids).query(this::mapUser).list();
    }

    @Override
    public User insert(String normalizedEmail, String passwordHash, String fullName) {
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        String firstName = space > 0 ? trimmed.substring(0, space) : trimmed;
        String lastName = space > 0 ? trimmed.substring(space + 1).trim() : null;
        try {
            return jdbcClient
                    .sql("""
                            INSERT INTO identity.users (email, password_hash, full_name, first_name, last_name)
                            VALUES (:email, :passwordHash, :fullName, :firstName, :lastName)
                            RETURNING id, email, password_hash, full_name, role, created_at, updated_at
                            """)
                    .param("email", normalizedEmail)
                    .param("passwordHash", passwordHash)
                    .param("fullName", trimmed)
                    .param("firstName", firstName)
                    .param("lastName", lastName, java.sql.Types.VARCHAR)
                    .query(this::mapUser)
                    .single();
        } catch (DuplicateKeyException ex) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }
    }

    @Override
    public Optional<Instant> findLockedUntil(UUID userId) {
        return jdbcClient
                .sql("SELECT locked_until FROM identity.users WHERE id = :id AND locked_until IS NOT NULL")
                .param("id", userId)
                .query((rs, rowNum) ->
                        rs.getObject("locked_until", OffsetDateTime.class).toInstant())
                .optional();
    }

    @Override
    public boolean recordFailedLogin(UUID userId, int maxAttempts, Instant lockUntil) {
        // The counter only returns to 0 on the increment that reaches maxAttempts, so 0 means "locked now".
        Integer newCount = jdbcClient
                .sql("""
                        UPDATE identity.users
                        SET failed_login_count = CASE
                                WHEN failed_login_count + 1 >= :maxAttempts THEN 0
                                ELSE failed_login_count + 1
                            END,
                            locked_until = CASE
                                WHEN failed_login_count + 1 >= :maxAttempts THEN :lockUntil
                                ELSE locked_until
                            END
                        WHERE id = :id
                        RETURNING failed_login_count
                        """)
                .param("id", userId)
                .param("maxAttempts", maxAttempts)
                .param("lockUntil", OffsetDateTime.ofInstant(lockUntil, ZoneOffset.UTC))
                .query(Integer.class)
                .single();
        return newCount == 0;
    }

    @Override
    public void resetFailedLogins(UUID userId) {
        jdbcClient.sql("""
                        UPDATE identity.users
                        SET failed_login_count = 0, locked_until = NULL
                        WHERE id = :id AND (failed_login_count > 0 OR locked_until IS NOT NULL)
                        """).param("id", userId).update();
    }

    @Override
    public void markEmailVerified(UUID userId, Instant now) {
        jdbcClient
                .sql("UPDATE identity.users SET email_verified_at = coalesce(email_verified_at, :now) WHERE id = :id")
                .param("id", userId)
                .param("now", OffsetDateTime.ofInstant(now, ZoneOffset.UTC))
                .update();
    }

    @Override
    public void updatePasswordHash(UUID userId, String passwordHash) {
        jdbcClient
                .sql("UPDATE identity.users SET password_hash = :passwordHash, updated_at = NOW() WHERE id = :id")
                .param("id", userId)
                .param("passwordHash", passwordHash)
                .update();
    }

    @Override
    public Optional<UserProfile> findProfileById(UUID userId) {
        return jdbcClient.sql("""
                        SELECT id, email, first_name, last_name, nickname, full_name, avatar_url,
                            email_verified_at IS NOT NULL AS email_verified
                        FROM identity.users
                        WHERE id = :id
                        """).param("id", userId).query(this::mapProfile).optional();
    }

    @Override
    public UserProfile updateProfile(
            UUID userId, String firstName, String lastName, String nickname, String fullName, String avatarUrl) {
        return jdbcClient
                .sql("""
                        UPDATE identity.users
                        SET first_name = :firstName,
                            last_name = :lastName,
                            nickname = :nickname,
                            full_name = :fullName,
                            avatar_url = :avatarUrl,
                            updated_at = NOW()
                        WHERE id = :id
                        RETURNING id, email, first_name, last_name, nickname, full_name, avatar_url,
                            email_verified_at IS NOT NULL AS email_verified
                        """)
                .param("id", userId)
                .param("firstName", firstName)
                .param("lastName", lastName, java.sql.Types.VARCHAR)
                .param("nickname", nickname, java.sql.Types.VARCHAR)
                .param("fullName", fullName)
                .param("avatarUrl", avatarUrl, java.sql.Types.VARCHAR)
                .query(this::mapProfile)
                .single();
    }

    private UserProfile mapProfile(ResultSet rs, int rowNum) throws SQLException {
        return new UserProfile(
                rs.getObject("id", UUID.class),
                rs.getString("email"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("nickname"),
                rs.getString("full_name"),
                rs.getString("avatar_url"),
                rs.getBoolean("email_verified"));
    }

    private User mapUser(ResultSet rs, int rowNum) throws SQLException {
        return new User(
                rs.getObject("id", UUID.class),
                rs.getString("email"),
                rs.getString("password_hash"),
                rs.getString("full_name"),
                rs.getString("role"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getObject("updated_at", OffsetDateTime.class).toInstant());
    }
}
