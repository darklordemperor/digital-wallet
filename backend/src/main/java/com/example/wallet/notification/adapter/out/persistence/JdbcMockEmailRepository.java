package com.example.wallet.notification.adapter.out.persistence;

import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.notification.application.port.out.MockMailboxRepository;
import com.example.wallet.notification.domain.model.MockEmail;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Mock email: stores the message for the in-app Mailbox instead of sending it. Logs only the subject. */
@Repository
public class JdbcMockEmailRepository implements EmailSender, MockMailboxRepository {

    private static final Logger log = LoggerFactory.getLogger(JdbcMockEmailRepository.class);

    private final JdbcClient jdbcClient;

    public JdbcMockEmailRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void send(UUID userId, String toEmail, String subject, String body) {
        jdbcClient
                .sql("INSERT INTO notification.mock_emails (user_id, to_email, subject, body)"
                        + " VALUES (:userId, :to, :subject, :body)")
                .param("userId", userId)
                .param("to", toEmail)
                .param("subject", subject)
                .param("body", body)
                .update();
        // Never log the body: it holds the one-time code.
        log.info("Mock email stored for user {}: {}", userId, subject);
    }

    @Override
    public List<MockEmail> findRecent(UUID userId, int limit) {
        return jdbcClient
                .sql("SELECT id, user_id, to_email, subject, body, created_at FROM notification.mock_emails"
                        + " WHERE user_id = :userId ORDER BY created_at DESC, id DESC LIMIT :limit")
                .param("userId", userId)
                .param("limit", limit)
                .query((rs, rowNum) -> new MockEmail(
                        rs.getObject("id", UUID.class),
                        rs.getObject("user_id", UUID.class),
                        rs.getString("to_email"),
                        rs.getString("subject"),
                        rs.getString("body"),
                        rs.getObject("created_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    @Override
    public int deleteCreatedBefore(Instant cutoff, int limit) {
        return jdbcClient
                .sql("""
                        DELETE FROM notification.mock_emails
                        WHERE id IN (
                            SELECT id
                            FROM notification.mock_emails
                            WHERE created_at < :cutoff
                            ORDER BY created_at ASC
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC))
                .param("limit", limit)
                .update();
    }
}
