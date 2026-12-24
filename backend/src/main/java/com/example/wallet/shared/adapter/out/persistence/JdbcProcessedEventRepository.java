package com.example.wallet.shared.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.ProcessedEventRepository;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcProcessedEventRepository implements ProcessedEventRepository {

    private final JdbcClient jdbcClient;

    public JdbcProcessedEventRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean markProcessedIfNew(String consumerGroup, UUID eventId) {
        int inserted = jdbcClient
                .sql("""
                        INSERT INTO shared.processed_events (consumer_group, event_id)
                        VALUES (:consumerGroup, :eventId)
                        ON CONFLICT (consumer_group, event_id) DO NOTHING
                        """)
                .param("consumerGroup", consumerGroup)
                .param("eventId", eventId)
                .update();
        return inserted > 0;
    }
}
