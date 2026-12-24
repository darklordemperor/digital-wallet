package com.example.wallet.shared.adapter.out.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.config.TraceContextCodec;
import com.example.wallet.shared.domain.model.OutboxEvent;
import io.micrometer.tracing.Tracer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.kafka.core.KafkaTemplate;

class OutboxEventPublisherTest {

    private final OutboxEventRepository outbox = mock();
    private final KafkaTemplate<String, String> kafka = mock();
    private final OutboxEventPublisher publisher = new OutboxEventPublisher(
            outbox, kafka, new TraceContextCodec(new StaticListableBeanFactory().getBeanProvider(Tracer.class)));
    private final List<OutboxEvent> events =
            Stream.of("a", "b", "c").map(OutboxEventPublisherTest::event).toList();

    @Test
    void aBatchShouldBeMarkedAtOnceWhenAllIsConfirmed() {
        given(outbox.tryBecomePublisher()).willReturn(true);
        given(outbox.claimUnpublishedBatch(OutboxEventPublisher.BATCH_SIZE)).willReturn(events);
        given(kafka.send(anyRecord())).willReturn(CompletableFuture.completedFuture(null));

        assertThat(publisher.publishPendingEvents()).isEqualTo(3);
        verify(outbox).markPublished(ids(3));
    }

    /** "c" was confirmed, but it stays: sending it again is safe, and forgetting "b" is not. */
    @Test
    void onlyEventsBeforeTheFirstFailureShouldBeMarked() {
        given(outbox.tryBecomePublisher()).willReturn(true);
        given(outbox.claimUnpublishedBatch(OutboxEventPublisher.BATCH_SIZE)).willReturn(events);
        given(kafka.send(anyRecord()))
                .willReturn(
                        CompletableFuture.completedFuture(null),
                        CompletableFuture.failedFuture(new IllegalStateException("broker is down")),
                        CompletableFuture.completedFuture(null));

        assertThat(publisher.publishPendingEvents()).isEqualTo(1);
        verify(outbox).markPublished(ids(1));
    }

    @Test
    void eventsSentBeforeTheProducerFailedShouldStillBeMarked() {
        given(outbox.tryBecomePublisher()).willReturn(true);
        given(outbox.claimUnpublishedBatch(OutboxEventPublisher.BATCH_SIZE)).willReturn(events);
        given(kafka.send(anyRecord()))
                .willReturn(CompletableFuture.completedFuture(null))
                .willThrow(new IllegalStateException("no metadata"));

        assertThat(publisher.publishPendingEvents()).isEqualTo(1);
        verify(outbox).markPublished(ids(1));
    }

    @Test
    void onlyOneInstanceShouldPublishAtATime() {
        given(outbox.tryBecomePublisher()).willReturn(false);

        assertThat(publisher.publishPendingEvents()).isEqualTo(OutboxEventPublisher.BUSY);
        verify(kafka, never()).send(anyRecord());
    }

    private List<UUID> ids(int count) {
        return events.stream().limit(count).map(OutboxEvent::id).toList();
    }

    private static ProducerRecord<String, String> anyRecord() {
        return any();
    }

    private static OutboxEvent event(String payload) {
        return new OutboxEvent(
                UUID.randomUUID(), "USER", UUID.randomUUID(), "topic", payload, null, Instant.EPOCH, null);
    }
}
