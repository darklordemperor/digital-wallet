# Listener retries and fixed backoff

**English** · [ภาษาไทย](../../th/concepts/kafka-retries.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Retries and recovery

## Does every failed event get three attempts?

A temporary listener failure can clear on a later attempt. The two applications configure a fixed pause for retryable exceptions. An exception classified as non-retryable can go directly to recovery. A listener retry repeats processing of an existing message, without submitting a new transfer.

```mermaid
flowchart TD
    N0["Listener failure"] --> N1["Retryable"] --> N2["Wait 500 ms"] --> N3["Retry once"] --> N4["Still failing"] --> N5["Wait another 500 ms"] --> N6["Second retry"] --> N7["Recovery after failure"]
    N0 --> N8["Non-retryable"] --> N7
```

## How the wallet implements it

[KafkaConfig.java · L66–73](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L66-L73)

```java
@Bean
CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate, MeterRegistry meterRegistry) {
    DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
            kafkaTemplate, (record, ex) -> new TopicPartition(record.topic() + ".DLT", record.partition()));
    // Initial attempt + 2 retries (500ms apart) before routing to DLT; count every dead-lettered record.
    return new DefaultErrorHandler(
            (record, ex) -> {
                recoverer.accept(record, ex);
```

The backend attaches a recovery publisher to its error handler. The publisher sends to the original topic with a .DLT suffix and preserves the partition number. Successful handling at any attempt ends the retry sequence.

[KafkaConfig.java · L69–78](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L69-L78)

```java
            record.partition(),
            record.offset(),
            NestedExceptionUtils.getMostSpecificCause(ex)
                    .getClass()
                    .getSimpleName());
    meterRegistry
            .counter("wallet.kafka.dlt.records", "topic", record.topic())
            .increment();
},
new FixedBackOff(500L, 2L));
```

The notification service uses the same fixed backoff as [the backend](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L83-L87). Two retries after an initial attempt mean up to three attempts in this policy. The two pauses alone total one second. Handler work and recovery add time.

## What to check

The [malformed event test](../../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java#L153-L177) checks the dead-letter destination. That observation alone cannot establish an exact retry count. Compare listener recovery with [publisher retries](at-least-once.md), which happen at an earlier boundary.

---

Previous · [Debezium outbox event routing](debezium-event-router.md) · Next · [Dead-letter topics and isolation](dead-letter-topics.md)
