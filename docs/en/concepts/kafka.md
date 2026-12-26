# Kafka events and consumer groups

**English** · [ภาษาไทย](../../th/concepts/kafka.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Infrastructure and delivery

## How does the notification service learn that a transfer happened?

Kafka stores events under named topics. A consumer group lets multiple running copies of one service share work. A different group can process the same topic for a separate purpose, such as reporting.

```mermaid
flowchart TD
    N0["Backend publisher"] --> N1["Transfer completed topic"]
    N1 --> N2["Notification group"] --> N3["Inbox"]
    N1 --> N4["Summary group"] --> N5["Daily totals"]
```

## How the wallet implements it

[OutboxEventPublisher.java · L97–106](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L97-L106)

```java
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
```

The publisher puts an event identifier in a record header, carries tracing information and sends the record asynchronously. The identifier follows a particular message through retries.

[NotificationConsumers.java · L63–70](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L63-L70)

```java
@KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
@Transactional
public void onTransferCompleted(ConsumerRecord<String, String> record) {
    log.info("Processing transfer notification from {}", record.topic());
    TransferCompleted event = objectMapper.readValue(record.value(), TransferCompleted.class);
    if (!isNew(record, event.transferId())) {
        return;
    }
```

The listener selects a topic and group, decodes the event and decides whether to continue. Multiple instances in this group share partitions. A redelivery can still reach a listener, so the handler checks the event before writing.

## What to check

See [the three consumer groups](kafka-consumer-groups.md) and [how keys differ from event IDs](kafka-event-identity.md). Compare [the event contracts](../../events) with the fields consumed by the notification service. The [summary consumer test](../../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java) shows another use of the same payment event.

---

Previous · [Transactional outbox](outbox.md) · Next · [Consumer deduplication](deduplication.md)
