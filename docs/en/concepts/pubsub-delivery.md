# After-commit broadcasting and duplicate suppression

**English** · [ภาษาไทย](../../th/concepts/pubsub-delivery.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Live updates and operations

## Why does an open page get only one copy of its own server’s broadcast?

The instance that handles a Kafka message may have connected browsers of its own. It delivers locally first, then broadcasts to its peers. Redis can send that broadcast back to the originating subscriber as well. The sender ID lets the service recognize its own copy.

```mermaid
flowchart TD
    N0["Inbox transaction commits"] --> N1["Instance A sends locally"] --> N2["Redis channel"]
    N2 --> N3["A sees its own ID"] --> N4["Ignore echo"]
    N2 --> N5["B sees a different ID"] --> N6["Deliver to local pages for this user"]
```

## How the wallet implements it

[LiveUpdates.java · L59–70](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L59-L70)

```java
/** After the commit, so that a page which reads the inbox on this signal finds the notification there. */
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

The listener runs after the inbox transaction commits. A browser responding to the signal can already read the stored item. Local delivery happens even when Redis is disabled. With a subscription configured, the outgoing message includes the sender instance and intended user.

[LiveUpdates.java · L78–83](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L78-L83)

```java
private void receive(String message) {
    Broadcast broadcast = objectMapper.readValue(message, Broadcast.class);
    if (!instanceId.equals(broadcast.sender())) {
        hub.sendToUser(broadcast.userId(), broadcast.name(), broadcast.data());
    }
}
```

Each subscriber compares the sender to its own instance ID. Only peers pass the message to their local user connections. This prevents a broadcast echo. Reprocessing a Kafka event is a separate problem handled by [consumer deduplication](deduplication.md).

## What to check

Read [the two-instance test](../../../notification-service/src/test/java/com/example/notification/adapter/in/web/LiveUpdatesTest.java#L46-L50). It expects delivery on B and exactly one send on A. That assertion covers this broadcast scenario, without promising a durable or exactly-once delivery to every browser.

---

Previous · [Notification request limits](notification-limits.md) · Next · [Pub/Sub reconnects and missed updates](pubsub-recovery.md)
