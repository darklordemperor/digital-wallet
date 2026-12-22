package com.example.wallet.shared.application.port.out;

import com.example.wallet.shared.domain.model.OutboxEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository {

    OutboxEvent insert(String aggregateType, UUID aggregateId, String eventType, String payloadJson);

    List<OutboxEvent> claimUnpublishedBatch(int limit);

    void markPublished(UUID eventId);

    /** Deletes up to {@code limit} already-published events older than {@code cutoff}; returns rows deleted. */
    int deletePublishedBefore(Instant cutoff, int limit);
}
