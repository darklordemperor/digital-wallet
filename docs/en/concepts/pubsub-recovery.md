# Pub/Sub reconnects and missed updates

**English** · [ภาษาไทย](../../th/concepts/pubsub-recovery.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Live updates and operations

## What does an offline subscriber see when it reconnects?

A Redis channel broadcasts to current subscribers. It keeps no backlog for a disconnected notification instance. The inbox in PostgreSQL gives a returning customer a way to see notifications that arrived during the gap.

```mermaid
flowchart TD
    N0["Redis unavailable"] --> N1["Local clients can receive update"]
    N0 --> N2["Remote subscriber misses update"] --> N3["Read stored inbox"]
    N4["Connection restored"] --> N5["Receive future broadcasts"]
```

## How the wallet implements it

[LiveUpdates.java · L85–100](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L85-L100)

```java
/** The first connection is tried until Redis is there. After that the container reconnects by itself. */
@Scheduled(fixedDelay = 5_000)
void subscribe() {
    if (subscription == null || subscription.isRunning()) {
        return;
    }
    try {
        subscription.start();
        log.info("Listening for live updates of other instances");
    } catch (RuntimeException ex) {
        subscription.stop();
        log.warn(
                "Cannot listen for live updates of other instances yet: {}",
                ex.getClass().getSimpleName());
    }
}
```

The scheduled method retries initial subscription with a five-second delay. It skips work when the subscription is disabled or already running. After connection, the Redis listener container handles reconnects. Starting a subscription does not request old messages.

[LiveUpdatesTest.java · L52–57](../../../notification-service/src/test/java/com/example/notification/adapter/in/web/LiveUpdatesTest.java#L52-L57)

```java
// Without Redis the pages of the instance that handled the event still get it.
pause(redis, true);
UUID other = UUID.randomUUID();
a.send(new LiveUpdate(other, "transfer-received", Map.of()));
verify(hubA).sendToUser(other, "transfer-received", "{}");
pause(redis, false);
```

The integration test pauses Redis and confirms the publishing instance still calls its local hub. The [publish failure handler](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java#L71-L76) logs a warning. The earlier inbox commit remains intact even if the other instances never receive this update.

## What to check

Compare this with [Kafka offsets](kafka-offsets.md). A Kafka group can resume at a stored position within retention. For Redis live updates, check the inbox and the [SSE connection](sse.md) separately.

---

Previous · [After-commit broadcasting and duplicate suppression](pubsub-delivery.md) · Next · [Redis memory pressure and eviction](redis-monitoring.md)
