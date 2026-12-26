# Consumer deduplication

**English** · [ภาษาไทย](../../th/concepts/deduplication.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Infrastructure and delivery

## What if one event arrives twice?

A publisher can lose a confirmation after Kafka accepts a message. Two deliveries may describe one transfer. The notification service records which events its group has processed so a replay does not create a second inbox item.

```mermaid
flowchart TD
    N0["Read event ID"] --> N1["Check group and ID"]
    N1 --> N2["Already processed"] --> N3["Return"]
    N1 --> N4["First delivery"] --> N5["Save notification"] --> N6["Commit"]
```

## How the wallet implements it

[NotificationConsumers.java · L104–113](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L104-L113)

```java
private boolean isNew(ConsumerRecord<String, String> record, UUID fallbackId) {
    Header header = record.headers().lastHeader(EVENT_ID_HEADER);
    UUID eventId = header == null || header.value() == null
            ? fallbackId
            : UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
    if (eventId == null) {
        throw new IllegalArgumentException("Record on " + record.topic() + " has no " + EVENT_ID_HEADER);
    }
    return processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId);
}
```

The normal identity comes from the event header. The transfer handler supplies a transfer ID fallback when the header is missing. If neither identity exists, the helper rejects the record. Scoping by group lets other groups process it independently.

[NotificationConsumers.java · L63–77](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L63-L77)

```java
@KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
@Transactional
public void onTransferCompleted(ConsumerRecord<String, String> record) {
    log.info("Processing transfer notification from {}", record.topic());
    TransferCompleted event = objectMapper.readValue(record.value(), TransferCompleted.class);
    if (!isNew(record, event.transferId())) {
        return;
    }
    // Best effort: users who are offline see it in their inbox instead.
    notificationsUseCase
            .transferReceived(
                    event.toUserId(), event.senderName(), event.transferId(), event.amount(), event.currency())
            .ifPresent(n -> events.publishEvent(
                    new LiveUpdate(event.toUserId(), "transfer-received", LiveNotification.from(n, event))));
}
```

The listener is transactional. [Replaying a dead letter](dead-letter-replay.md) can reach every group again, so this check also protects groups that already succeeded. A duplicate exits before notification creation. On a new event, the marker and database work participate in the same transaction. The live update is handled after commit.

## What to check

Compare this key with [payment idempotency](idempotency.md). An HTTP retry should reuse the payment key. A Kafka replay should retain the event ID. These checks protect different database writes.

---

Previous · [Kafka events and consumer groups](kafka.md) · Next · [Redis Pub/Sub](redis.md)
