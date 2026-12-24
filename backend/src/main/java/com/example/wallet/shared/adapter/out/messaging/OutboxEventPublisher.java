package com.example.wallet.shared.adapter.out.messaging;

import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.config.TraceContextCodec;
import com.example.wallet.shared.domain.model.OutboxEvent;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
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

    /** Another instance is publishing right now. */
    static final int BUSY = -1;

    /** For the whole batch. Kafka normally needs milliseconds. */
    private static final Duration CONFIRMATION_TIMEOUT = Duration.ofSeconds(5);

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

    /**
     * Publishes the oldest waiting events and returns how many were sent, or {@link #BUSY}. {@link OutboxPump} decides
     * when.
     *
     * <p>All events of the batch are on their way at once, and the confirmations are collected afterwards. One round
     * trip per event would limit the whole application to the speed of that round trip. The producer keeps the order
     * within a partition. Only the events before the first failure count as sent. Later ones may have arrived too and
     * are then sent again, which consumers recognise by the event id.
     */
    @Transactional
    public int publishPendingEvents() {
        if (!outboxEventRepository.tryBecomePublisher()) {
            return BUSY;
        }
        List<OutboxEvent> batch = outboxEventRepository.claimUnpublishedBatch(BATCH_SIZE);
        List<CompletableFuture<?>> confirmations = new ArrayList<>();
        List<UUID> published = new ArrayList<>();
        OutboxEvent current = null;
        try {
            for (OutboxEvent event : batch) {
                current = event;
                confirmations.add(send(event));
            }
        } catch (Exception ex) {
            logFailure(current, ex);
        }
        long deadline = System.nanoTime() + CONFIRMATION_TIMEOUT.toNanos();
        try {
            for (int i = 0; i < confirmations.size(); i++) {
                current = batch.get(i);
                confirmations.get(i).get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
                published.add(current.id());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException ex) {
            // The rest stays in the outbox for the next run.
            logFailure(current, ex);
        }
        if (!published.isEmpty()) {
            outboxEventRepository.markPublished(published);
        }
        return published.size();
    }

    private CompletableFuture<?> send(OutboxEvent event) throws Exception {
        ProducerRecord<String, String> record =
                new ProducerRecord<>(event.eventType(), event.aggregateId().toString(), event.payloadJson());
        record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
        // Continue the trace of the request that wrote the row (span "outbox publish" + traceparent header).
        return traceContextCodec.runInChildSpan(
                event.traceParent(),
                "outbox publish " + event.eventType(),
                (key, value) -> record.headers().add(key, value.getBytes(StandardCharsets.UTF_8)),
                () -> {
                    log.info("Sending outbox event to {}", record.topic());
                    return kafkaTemplate.send(record);
                });
    }

    private static void logFailure(OutboxEvent event, Exception ex) {
        log.error("Failed to publish outbox event {} to topic {}", event.id(), event.eventType(), ex);
    }
}
