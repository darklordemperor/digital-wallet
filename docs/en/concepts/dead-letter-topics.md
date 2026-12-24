# Dead-letter topics and isolation

**English** · [ภาษาไทย](../../th/concepts/dead-letter-topics.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Retries and recovery

## Can an unreadable email stop every message behind it?

A dead-letter topic stores a failed record separately so that processing can continue when recovery succeeds. The original business transaction may already have committed. A dead letter describes a delivery problem and does not reverse the transfer.

```mermaid
flowchart TD
    N0["Unreadable record"] --> N1["Recovery publisher"] --> N2["Source topic plus DLT suffix"]
    N1 --> N3["Recovery succeeds"] --> N4["Next record can proceed"]
    N2 --> N5["Inspect and fix cause"]
```

## How the wallet implements it

[KafkaConfig.java · L33–39](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L33-L39)

```java
/** The wallet declares its topics as well, so either side can start first. */
@Bean
NewTopics topics(@Value("${notification.kafka-replication-factor:1}") int replicas) {
    return new NewTopics(Stream.of(TRANSFER_COMPLETED_TOPIC, NOTIFICATION_REQUESTED_TOPIC, EMAIL_REQUESTED_TOPIC)
            .flatMap(name -> Stream.of(topic(name, replicas), topic(name + DEAD_LETTER_SUFFIX, replicas)))
            .toArray(NewTopic[]::new));
}
```

The notification service declares each source topic and its partner with a .DLT suffix. The [topic builder](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L41-L53) uses three partitions. Its email name prefix also matches the email dead-letter topic, so both request one-day retention.

[NotificationServiceIntegrationTest.java · L201–209](../../../notification-service/src/test/java/com/example/notification/NotificationServiceIntegrationTest.java#L201-L209)

```java
void unreadableEventShouldGoToTheDeadLetterTopicAndNotBlockTheNextOne() throws Exception {
    UUID user = UUID.randomUUID();
    String key = "key"; // the same partition as the readable one after it
    kafkaTemplate.send(EMAIL_REQUESTED, key, "{not json").get(5, TimeUnit.SECONDS);
    send(EMAIL_REQUESTED, UUID.randomUUID(), emailRequested(user, "After"));

    waitUntil(() -> count("mock_emails", user) == 1);
    assertThat(deadLetterKeys(EMAIL_REQUESTED + ".DLT", key)).contains(key);
}
```

This test submits malformed email JSON followed by a valid request. It checks for a stored email and the failed key in the dead-letter topic. A working next message and a quarantined earlier message can coexist.

## What to check

Compare [the backend declarations](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L38-L51) for transfer completion and reversal. Identify the original group before deciding whether to [replay a dead letter](dead-letter-replay.md). A shared topic can contain failures from different consumers.

---

Previous · [Listener retries and fixed backoff](kafka-retries.md) · Next · [Dead-letter inspection and replay](dead-letter-replay.md)
