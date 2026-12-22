package com.example.wallet.shared.adapter.in.kafka;

import com.example.wallet.shared.adapter.out.messaging.OutboxEventPublisher;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

/** Reads the outbox event id that every consumer uses to drop redelivered events. */
public final class EventIds {

    private EventIds() {}

    /** The id from the record header, or {@code fallbackId} for records published without one. */
    public static UUID resolve(ConsumerRecord<String, String> record, UUID fallbackId) {
        Header header = record.headers().lastHeader(OutboxEventPublisher.EVENT_ID_HEADER);
        if (header != null && header.value() != null) {
            return UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
        }
        return fallbackId;
    }
}
