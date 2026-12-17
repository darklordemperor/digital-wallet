package com.example.wallet.adapter.out.persistence;

import com.example.wallet.application.port.out.OutboxEventRepository;
import com.example.wallet.domain.model.OutboxEvent;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOutboxEventRepository implements OutboxEventRepository {

    private final JdbcClient jdbcClient;

    public JdbcOutboxEventRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public OutboxEvent insert(String aggregateType, UUID aggregateId, String eventType, String payloadJson) {
        return jdbcClient
                .sql("""
                        INSERT INTO outbox_events (aggregate_type, aggregate_id, event_type, payload)
                        VALUES (:aggregateType, :aggregateId, :eventType, CAST(:payload AS jsonb))
                        RETURNING id, aggregate_type, aggregate_id, event_type, payload::text,
                                  published_at, created_at
                        """)
                .param("aggregateType", aggregateType)
                .param("aggregateId", aggregateId)
                .param("eventType", eventType)
                .param("payload", payloadJson)
                .query(this::mapOutboxEvent)
                .single();
    }

    @Override
    public List<OutboxEvent> claimUnpublishedBatch(int limit) {
        return jdbcClient
                .sql("""
                        SELECT id, aggregate_type, aggregate_id, event_type, payload::text,
                               published_at, created_at
                        FROM outbox_events
                        WHERE published_at IS NULL
                        ORDER BY created_at ASC
                        LIMIT :limit
                        FOR UPDATE SKIP LOCKED
                        """)
                .param("limit", limit)
                .query(this::mapOutboxEvent)
                .list();
    }

    @Override
    public void markPublished(UUID eventId) {
        jdbcClient.sql("""
                        UPDATE outbox_events
                        SET published_at = NOW()
                        WHERE id = :id
                        """).param("id", eventId).update();
    }

    private OutboxEvent mapOutboxEvent(ResultSet rs, int rowNum) throws SQLException {
        OffsetDateTime publishedAt = rs.getObject("published_at", OffsetDateTime.class);
        return new OutboxEvent(
                rs.getObject("id", UUID.class),
                rs.getString("aggregate_type"),
                rs.getObject("aggregate_id", UUID.class),
                rs.getString("event_type"),
                rs.getString("payload"),
                publishedAt != null ? publishedAt.toInstant() : null,
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
