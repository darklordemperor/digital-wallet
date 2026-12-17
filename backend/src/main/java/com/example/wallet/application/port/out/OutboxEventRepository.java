package com.example.wallet.application.port.out;

import com.example.wallet.domain.model.OutboxEvent;
import java.util.List;
import java.util.UUID;

public interface OutboxEventRepository {

    OutboxEvent insert(String aggregateType, UUID aggregateId, String eventType, String payloadJson);

    List<OutboxEvent> claimUnpublishedBatch(int limit);

    void markPublished(UUID eventId);
}
