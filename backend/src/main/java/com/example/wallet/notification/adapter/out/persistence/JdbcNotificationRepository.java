package com.example.wallet.notification.adapter.out.persistence;

import com.example.wallet.notification.application.port.out.NotificationRepository;
import com.example.wallet.notification.domain.model.Notification;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcNotificationRepository implements NotificationRepository {

    private static final String COLUMNS = "id, user_id, type, title, body, reference_id, read_at, created_at";

    private final JdbcClient jdbcClient;

    public JdbcNotificationRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<Notification> insertIfAbsent(
            UUID userId, String type, String title, String body, UUID referenceId) {
        return jdbcClient
                .sql("INSERT INTO notification.notifications (user_id, type, title, body, reference_id)"
                        + " VALUES (:userId, :type, :title, :body, :referenceId)"
                        + " ON CONFLICT ON CONSTRAINT notifications_dedupe_unique DO NOTHING"
                        + " RETURNING " + COLUMNS)
                .param("userId", userId)
                .param("type", type)
                .param("title", title)
                .param("body", body)
                .param("referenceId", referenceId, Types.OTHER)
                .query(this::map)
                .optional();
    }

    @Override
    public List<Notification> findRecent(UUID userId, int limit) {
        return jdbcClient
                .sql("SELECT " + COLUMNS + " FROM notification.notifications WHERE user_id = :userId"
                        + " ORDER BY created_at DESC, id DESC LIMIT :limit")
                .param("userId", userId)
                .param("limit", limit)
                .query(this::map)
                .list();
    }

    @Override
    public long countUnread(UUID userId) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM notification.notifications WHERE user_id = :userId AND read_at IS NULL")
                .param("userId", userId)
                .query(Long.class)
                .single();
    }

    @Override
    public boolean markRead(UUID userId, UUID notificationId) {
        // Owner check in the WHERE clause; already-read rows count as success (idempotent).
        return jdbcClient
                        .sql("UPDATE notification.notifications SET read_at = COALESCE(read_at, NOW())"
                                + " WHERE id = :id AND user_id = :userId")
                        .param("id", notificationId)
                        .param("userId", userId)
                        .update()
                > 0;
    }

    @Override
    public int markAllRead(UUID userId) {
        return jdbcClient
                .sql("UPDATE notification.notifications SET read_at = NOW() WHERE user_id = :userId"
                        + " AND read_at IS NULL")
                .param("userId", userId)
                .update();
    }

    private Notification map(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime readAt = rs.getObject("read_at", OffsetDateTime.class);
        return new Notification(
                rs.getObject("id", UUID.class),
                rs.getObject("user_id", UUID.class),
                rs.getString("type"),
                rs.getString("title"),
                rs.getString("body"),
                rs.getObject("reference_id", UUID.class),
                readAt == null ? null : readAt.toInstant(),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
