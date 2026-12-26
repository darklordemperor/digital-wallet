# Record keys, event IDs and offsets

**English** · [ภาษาไทย](../../th/concepts/kafka-event-identity.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Event design and delivery

## Which number identifies a payment and which identifies a delivery?

A message carries several references. The transfer ID identifies the business operation. The event ID identifies the outbox event. Kafka assigns an offset within a topic partition. The same event can be published again at a new offset.

```mermaid
flowchart TD
    N0["Event type"] --> N1["Topic"]
    N2["Transfer ID"] --> N3["Record key"] --> N4["Partition"]
    N5["Outbox row ID"] --> N6["Event header"] --> N7["Duplicate check"]
    N4 --> N8["Offset assigned on append"]
```

## How the wallet implements it

[OutboxEventPublisher.java · L94–97](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L94-L97)

```java
private CompletableFuture<?> send(OutboxEvent event) throws Exception {
    ProducerRecord<String, String> record =
            new ProducerRecord<>(event.eventType(), event.aggregateId().toString(), event.payloadJson());
    record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
```

The application publisher uses the event type as topic, aggregate ID as key and JSON as value. The transfer use case supplies [the transfer ID](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L240) as aggregate ID. The separate header contains the outbox row ID.

[EventIds.java · L14–21](../../../backend/src/main/java/com/example/wallet/shared/adapter/in/kafka/EventIds.java#L14-L21)

```java
/** The id from the record header, or {@code fallbackId} for records published without one. */
public static UUID resolve(ConsumerRecord<String, String> record, UUID fallbackId) {
    Header header = record.headers().lastHeader(OutboxEventPublisher.EVENT_ID_HEADER);
    if (header != null && header.value() != null) {
        return UUID.fromString(new String(header.value(), StandardCharsets.UTF_8));
    }
    return fallbackId;
}
```

Backend consumers prefer the header. If it is absent or has no value, the caller supplies a fallback. Reporting uses a transfer ID for completion and a reversal ID for reversal. A malformed UUID follows the error path instead of silently becoming a fallback.

## What to check

Compare [the notification helper](../../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java#L104-L113) with its callers. A completion has a fallback, while email requests supply none. Keep the original event header when replaying so the [deduplication check](deduplication.md) recognizes the event.

---

Previous · [Kafka consumer groups](kafka-consumer-groups.md) · Next · [Event schema evolution](event-schema-evolution.md)
