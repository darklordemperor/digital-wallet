# Kafka retries and dead-letter topics

**English** · [ภาษาไทย](../../th/concepts/dead-letter.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · API resilience

## What if a consumer keeps failing on one message?

A consumer can encounter a record it cannot process. The backend configures retries for eligible failures and a separate topic for records sent to recovery. Operators can investigate an isolated record without treating its payment as a new transfer.

```mermaid
flowchart TD
    N0["Listener failure"] --> N1["Retryable error"] --> N2["Retry budget"]
    N2 --> N3["Success"] --> N4["Continue"]
    N2 --> N5["Exhausted"] --> N6["Recovery publisher"] --> N7["Original topic plus .DLT"]
```

## How the wallet implements it

[KafkaConfig.java · L67–73](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L67-L73)

```java
CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate, MeterRegistry meterRegistry) {
    DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
            kafkaTemplate, (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
    // Initial attempt + 2 retries (500ms apart) before routing to DLT; count every dead-lettered record.
    return new DefaultErrorHandler(
            (record, ex) -> {
                recoverer.accept(record, ex);
```

The backend recovery publisher derives the destination from the source topic and preserves the partition number. A dead-letter record indicates a consumer problem. The original transfer may already be committed.

[KafkaConfig.java · L83–88](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L83-L88)

```java
                meterRegistry
                        .counter("wallet.kafka.dlt.records", "topic", record.topic())
                        .increment();
            },
            new FixedBackOff(500L, 2L));
}
```

The fixed delay is 500 milliseconds with two retries after the first attempt for retryable failures. The handler increments a topic-specific counter on recovery. The [notification service](kafka-retries.md) also configures this delay. See [dead-letter topics](dead-letter-topics.md) for the email retention rule and [replay](dead-letter-replay.md) for recovery after fixing a consumer.

## What to check

Use [the dead-letter runbook](../../observability/runbook.md#kafkadeadletterrecords). Compare the failure with [outbox publication](outbox.md). The outbox tracks messages waiting to leave the database. A listener failure occurs after publication.

---

Previous · [Problem Details and request IDs](problem-details.md) · Next · [Caching closed-month summaries](caching.md)
