package com.example.wallet.shared.adapter.out.messaging;

import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.config.TraceContextCodec;
import com.example.wallet.shared.domain.model.OutboxEvent;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OutboxEventPublisher {

    public static final String EVENT_ID_HEADER = "X-Event-Id";

    private static final Logger log = LoggerFactory.getLogger(OutboxEventPublisher.class);
    static final int BATCH_SIZE = 50;

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final TraceContextCodec traceContextCodec;

    public OutboxEventPublisher(
            OutboxEventRepository outboxEventRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            TraceContextCodec traceContextCodec) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.traceContextCodec = traceContextCodec;
    }

    /** Publishes the oldest waiting events and returns how many were sent. {@link OutboxPump} decides when. */
    @Transactional
    public int publishPendingEvents() {
        List<OutboxEvent> batch = outboxEventRepository.claimUnpublishedBatch(BATCH_SIZE);
        int published = 0;
        for (OutboxEvent event : batch) {
            try {
                ProducerRecord<String, String> record = new ProducerRecord<>(
                        event.eventType(), event.aggregateId().toString(), event.payloadJson());
                record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
                // Continue the trace of the request that wrote the row (span "outbox publish" + traceparent header).
                traceContextCodec.runInChildSpan(
                        event.traceParent(),
                        "outbox publish " + event.eventType(),
                        (key, value) -> record.headers().add(key, value.getBytes(StandardCharsets.UTF_8)),
                        () -> {
                            var result = kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
                            log.info("Published outbox event to {}", record.topic());
                            return result;
                        });
                outboxEventRepository.markPublished(event.id());
                published++;
            } catch (Exception ex) {
                log.error("Failed to publish outbox event {} to topic {}", event.id(), event.eventType(), ex);
                // Stop processing this batch; uncommitted events will be retried on next poll
                return published;
            }
        }
        return published;
    }
}
