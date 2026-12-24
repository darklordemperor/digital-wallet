package com.example.wallet.shared.application.port.out;

import com.example.wallet.shared.domain.model.OutboxEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository {

    OutboxEvent insert(String aggregateType, UUID aggregateId, String eventType, String payloadJson);

    /**
     * Makes this transaction the only one that publishes, until it ends. Returns {@code false} when another instance is
     * publishing. Two at once could overtake each other, and events of one user must stay in order.
     */
    boolean tryBecomePublisher();

    List<OutboxEvent> claimUnpublishedBatch(int limit);

    void markPublished(List<UUID> eventIds);

    /** Deletes up to {@code limit} already-published events older than {@code cutoff}; returns rows deleted. */
    int deletePublishedBefore(Instant cutoff, int limit);
}
