# Redis Pub/Sub

**English** · [ภาษาไทย](../../th/concepts/redis.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Infrastructure and delivery

## What if Arun is connected to a different server?

One notification instance handles a Kafka record, while another may own Arun’s browser connection. Redis Pub/Sub distributes the live update to listening instances. The durable inbox is the recovery path for a disconnected user.

```mermaid
flowchart TD
    N0["Instance A commits"] --> N1["Local pages on A"]
    N0 --> N2["Redis channel"] --> N3["Instance B"] --> N4["Local pages on B"]
    N2 --> N5["Instance A ignores echo"]
```

## How the wallet implements it

[LiveUpdates.java · L60–70](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L60-L70)

```java
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
void send(LiveUpdate update) {
    String data = objectMapper.writeValueAsString(update.payload());
    hub.sendToUser(update.userId(), update.name(), data);
    if (subscription == null) {
        return;
    }
    try {
        redis.convertAndSend(
                CHANNEL,
                objectMapper.writeValueAsString(new Broadcast(instanceId, update.userId(), update.name(), data)));
```

AFTER_COMMIT ensures the inbox entry is available before the browser hears about it. The instance sends locally first. With cross-instance broadcasting disabled, it stops there.

[LiveUpdates.java · L78–83](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L78-L83)

```java
private void receive(String message) {
    Broadcast broadcast = objectMapper.readValue(message, Broadcast.class);
    if (!instanceId.equals(broadcast.sender())) {
        hub.sendToUser(broadcast.userId(), broadcast.name(), broadcast.data());
    }
}
```

A broadcast contains the sender instance ID. The sender ignores its own copy, while peers deliver to their local connections for that user. A subscriber that is offline misses the live message.

## What to check

Read [LiveUpdatesTest](../../../notification-service/src/test/java/com/example/notification/adapter/in/web/LiveUpdatesTest.java). It covers multiple instances and single-instance operation without Redis. The [reconnect logic](pubsub-recovery.md) restores future broadcasts. Reopening the inbox retrieves stored items even when a live alert was missed.

---

Previous · [Consumer deduplication](deduplication.md) · Next · [Server-Sent Events](sse.md)
