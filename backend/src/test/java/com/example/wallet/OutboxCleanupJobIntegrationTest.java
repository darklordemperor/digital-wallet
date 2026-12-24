package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.shared.adapter.out.messaging.OutboxCleanupJob;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class OutboxCleanupJobIntegrationTest {

    @Autowired
    private OutboxCleanupJob outboxCleanupJob;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void cleanUpShouldDeleteOnlyPublishedEventsOlderThanRetention() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        UUID oldPublished = insertEvent(now.minus(Duration.ofDays(10)), now.minus(Duration.ofDays(10)));
        UUID recentPublished = insertEvent(now.minus(Duration.ofDays(1)), now.minus(Duration.ofDays(1)));
        UUID oldUnpublished = insertEvent(now.minus(Duration.ofDays(30)), null);

        int deleted = outboxCleanupJob.cleanUp();

        assertThat(deleted).isGreaterThanOrEqualTo(1);
        assertThat(exists(oldPublished)).isFalse();
        assertThat(exists(recentPublished)).isTrue();
        // Pending events must survive regardless of age, or they would never reach Kafka.
        assertThat(exists(oldUnpublished)).isTrue();
    }

    private UUID insertEvent(OffsetDateTime createdAt, OffsetDateTime publishedAt) {
        return jdbcClient
                .sql("""
                        INSERT INTO shared.outbox_events
                            (aggregate_type, aggregate_id, event_type, payload, created_at, published_at)
                        VALUES ('Test', :aggregateId, 'test.outbox.cleanup', CAST('{}' AS jsonb),
                                :createdAt, :publishedAt)
                        RETURNING id
                        """)
                .param("aggregateId", UUID.randomUUID())
                .param("createdAt", createdAt)
                .param("publishedAt", publishedAt)
                .query(UUID.class)
                .single();
    }

    private boolean exists(UUID id) {
        return jdbcClient
                        .sql("SELECT COUNT(*) FROM shared.outbox_events WHERE id = :id")
                        .param("id", id)
                        .query(Long.class)
                        .single()
                > 0;
    }
}
