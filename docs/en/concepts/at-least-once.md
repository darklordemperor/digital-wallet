# At-least-once delivery and partial failures

**English** · [ภาษาไทย](../../th/concepts/at-least-once.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Event design and delivery

## Why can a successful send be repeated?

Imagine a batch of three events. Kafka confirms the first, the second fails and the third is confirmed. The publisher records progress only through the first uninterrupted set of confirmations. The third event may appear again.

```mermaid
flowchart TD
    N0["Send A B and C"] --> N1["Confirm A"] --> N2["Mark A"]
    N0 --> N3["B fails"] --> N4["Leave B and C pending"] --> N5["Retry"]
    N0 --> N6["C may already be in Kafka"] --> N7["Duplicate possible"]
    N5 --> N7
```

## How the wallet implements it

[OutboxEventPublisher.java · L75–91](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L75-L91)

```java
long deadline = System.nanoTime() + CONFIRMATION_TIMEOUT.toNanos();
try {
    for (int i = 0; i < confirmations.size(); i++) {
        current = batch.get(i);
        confirmations.get(i).get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        published.add(current.id());
    }
} catch (InterruptedException ex) {
    Thread.currentThread().interrupt();
} catch (ExecutionException | TimeoutException ex) {
    // The rest stays in the outbox for the next run.
    logFailure(current, ex);
}
if (!published.isEmpty()) {
    outboxEventRepository.markPublished(published);
}
return published.size();
```

The publisher checks futures in batch order against a shared deadline. It accumulates IDs until an exception interrupts the loop, then updates those IDs. A crash before the database commits that update can also cause a repeat.

[OutboxEventPublisherTest.java · L45–56](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisherTest.java#L45-L56)

```java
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
```

The test supplies three futures with success, failure and success. It expects one marked ID. The third future can succeed even though the publisher never records it as complete during this run.

## What to check

Compare the three calls with [the transactional consumer](deduplication.md). Delivery can happen twice while the database effect happens once. Replaying with a fresh event ID would remove that protection.

---

Previous · [Event ordering across topics](event-ordering.md) · Next · [Eventual consistency and reporting](eventual-consistency.md)
