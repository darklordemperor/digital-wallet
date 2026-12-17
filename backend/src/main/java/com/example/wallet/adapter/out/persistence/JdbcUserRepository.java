package com.example.wallet.adapter.out.persistence;

import com.example.wallet.application.port.out.UserRepository;
import com.example.wallet.domain.exception.EmailAlreadyExistsException;
import com.example.wallet.domain.model.User;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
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
                        FROM users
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
                        FROM users
                        WHERE id = :id
                        """).param("id", id).query(this::mapUser).optional();
    }

    @Override
    public User insert(String normalizedEmail, String passwordHash, String fullName) {
        try {
            return jdbcClient
                    .sql("""
                            INSERT INTO users (email, password_hash, full_name)
                            VALUES (:email, :passwordHash, :fullName)
                            RETURNING id, email, password_hash, full_name, role, created_at, updated_at
                            """)
                    .param("email", normalizedEmail)
                    .param("passwordHash", passwordHash)
                    .param("fullName", fullName)
                    .query(this::mapUser)
                    .single();
        } catch (DuplicateKeyException ex) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }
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
