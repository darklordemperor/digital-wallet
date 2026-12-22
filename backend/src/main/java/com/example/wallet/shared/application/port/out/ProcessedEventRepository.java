package com.example.wallet.shared.application.port.out;

import java.util.UUID;

public interface ProcessedEventRepository {

    /**
     * Atomically records an event as processed for the given consumer group.
     *
     * @return true if this is the first time the event was seen, false if already processed.
     */
    boolean markProcessedIfNew(String consumerGroup, UUID eventId);
}
