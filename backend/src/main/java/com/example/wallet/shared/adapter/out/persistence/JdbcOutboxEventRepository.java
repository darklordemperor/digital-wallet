package com.example.wallet.shared.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.application.port.out.OutboxSignal;
import com.example.wallet.shared.config.TraceContextCodec;
import com.example.wallet.shared.domain.model.OutboxEvent;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOutboxEventRepository implements OutboxEventRepository {

    /** Arbitrary constant, different from the one of the audit chain. */
    private static final long PUBLISHER_LOCK = 7_241_903_355L;

    private final JdbcClient jdbcClient;
    private final TraceContextCodec traceContextCodec;
    private final ObjectProvider<OutboxSignal> outboxSignal;
    private final boolean sentFromTheLog;

    public JdbcOutboxEventRepository(
            JdbcClient jdbcClient,
            TraceContextCodec traceContextCodec,
            ObjectProvider<OutboxSignal> outboxSignal,
            @Value("${wallet.outbox.publisher:app}") String publisher) {
        this.jdbcClient = jdbcClient;
        this.traceContextCodec = traceContextCodec;
        // Looked up late: the publisher behind the signal reads the outbox through this class.
        this.outboxSignal = outboxSignal;
        this.sentFromTheLog = switch (publisher) {
            case "app" -> false;
            case "cdc" -> true;
            default -> throw new IllegalArgumentException("wallet.outbox.publisher must be app or cdc");
        };
    }

    @Override
    public OutboxEvent insert(String aggregateType, UUID aggregateId, String eventType, String payloadJson) {
        OutboxEvent event = jdbcClient
                .sql("""
                        INSERT INTO shared.outbox_events
                            (aggregate_type, aggregate_id, event_type, payload, trace_parent, published_at)
                        VALUES (:aggregateType, :aggregateId, :eventType, CAST(:payload AS jsonb), :traceParent,
                                CASE WHEN :sent THEN NOW() END)
                        RETURNING id, aggregate_type, aggregate_id, event_type, payload::text,
                                  published_at, created_at, trace_parent
                        """)
                .param("aggregateType", aggregateType)
                .param("aggregateId", aggregateId)
                .param("eventType", eventType)
                .param("payload", payloadJson)
                .param("traceParent", traceContextCodec.currentTraceParent())
                // Debezium reads the insert from PostgreSQL's log. For this application the work is done then.
                .param("sent", sentFromTheLog)
                .query(this::mapOutboxEvent)
                .single();
        if (!sentFromTheLog) {
            outboxSignal.getObject().eventWritten();
        }
        return event;
    }

    @Override
    public boolean tryBecomePublisher() {
        return jdbcClient
                .sql("SELECT pg_try_advisory_xact_lock(:key)")
                .param("key", PUBLISHER_LOCK)
                .query(Boolean.class)
                .single();
    }

    @Override
    public List<OutboxEvent> claimUnpublishedBatch(int limit) {
        return jdbcClient
                .sql("""
                        SELECT id, aggregate_type, aggregate_id, event_type, payload::text,
                               published_at, created_at, trace_parent
                        FROM shared.outbox_events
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
    public void markPublished(List<UUID> eventIds) {
        jdbcClient.sql("""
                        UPDATE shared.outbox_events
                        SET published_at = NOW()
                        WHERE id = ANY(:ids)
                        """).param("ids", eventIds.toArray(UUID[]::new)).update();
    }

    @Override
    public int deletePublishedBefore(Instant cutoff, int limit) {
        // Unpublished rows (published_at IS NULL) never match, so pending events are never lost.
        return jdbcClient
                .sql("""
                        DELETE FROM shared.outbox_events
                        WHERE id IN (
                            SELECT id
                            FROM shared.outbox_events
                            WHERE published_at < :cutoff
                            ORDER BY published_at ASC
                            LIMIT :limit
                            FOR UPDATE SKIP LOCKED
                        )
                        """)
                .param("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC))
                .param("limit", limit)
                .update();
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
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getString("trace_parent"));
    }
}
