package com.example.wallet.shared.adapter.out.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Outbox health gauges, evaluated on each scrape. Both queries use the partial index
 * {@code idx_outbox_events_unpublished} ({@code WHERE published_at IS NULL}).
 */
@Component
public class OutboxMetrics {

    public OutboxMetrics(MeterRegistry registry, JdbcClient jdbcClient) {
        Gauge.builder("wallet.outbox.pending", jdbcClient, OutboxMetrics::pendingCount)
                .description("Outbox events not yet published to Kafka")
                .register(registry);
        Gauge.builder("wallet.outbox.oldest.pending.age", jdbcClient, OutboxMetrics::oldestPendingAgeSeconds)
                .description("Age of the oldest unpublished outbox event (publisher lag)")
                .baseUnit("seconds")
                .register(registry);
    }

    private static double pendingCount(JdbcClient jdbcClient) {
        return jdbcClient
                .sql("SELECT COUNT(*) FROM shared.outbox_events WHERE published_at IS NULL")
                .query(Long.class)
                .single();
    }

    private static double oldestPendingAgeSeconds(JdbcClient jdbcClient) {
        Double age = jdbcClient.sql("""
                        SELECT COALESCE(EXTRACT(EPOCH FROM (NOW() - MIN(created_at))), 0)::float8
                        FROM shared.outbox_events
                        WHERE published_at IS NULL
                        """).query(Double.class).single();
        return age == null ? 0 : age;
    }
}
