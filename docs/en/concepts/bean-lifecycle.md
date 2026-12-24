# Bean lifecycle and shutdown

**English** · [ภาษาไทย](../../th/concepts/bean-lifecycle.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Startup and wiring

## What happens to a background worker when the wallet stops?

The outbox worker owns a thread executor. Spring manages the worker, so the worker can release that resource when its context closes. A normal shutdown gives pending work a chance to finish.

```mermaid
flowchart TD
    N0["Create worker"] --> N1["Allocate executor"] --> N2["Accept wakeups"] --> N3["Context closes"] --> N4["Stop accepting tasks"] --> N5["Wait up to ten seconds"]
    N5 --> N6["Finished"]
    N5 --> N7["Request interruption"]
```

## How the wallet implements it

[OutboxPump.java · L33–44](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L33-L44)

```java
private final OutboxEventPublisher publisher;
private final boolean publishAfterCommit;
private final ExecutorService executor = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().name("outbox-pump").factory());
private final AtomicBoolean runQueued = new AtomicBoolean();

public OutboxPump(
        OutboxEventPublisher publisher,
        @Value("${wallet.outbox.publish-after-commit:true}") boolean publishAfterCommit) {
    this.publisher = publisher;
    this.publishAfterCommit = publishAfterCommit;
}
```

The executor is created as an instance field. The constructor receives a publisher and a setting that defaults to true. These are initialized once for this worker, before its scheduled work runs.

[OutboxPump.java · L98–105](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L98-L105)

```java
/** Lets the current run end; what it does not reach stays in the outbox for the next start. */
@PreDestroy
void stop() throws InterruptedException {
    executor.shutdown();
    if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
        executor.shutdownNow();
    }
}
```

Spring invokes the `@PreDestroy` method during orderly destruction. shutdown stops new submissions. If the wait expires, `shutdownNow` requests interruption. This cannot guarantee that every task completed or that the callback ran after an abrupt process termination.

## What to check

Read the cleanup in [`OutboxPumpTest`](../../../backend/src/test/java/com/example/wallet/shared/adapter/out/messaging/OutboxPumpTest.java). Then follow [the outbox](outbox.md) to see why an unpublished event can survive the loss of a worker.

---

Previous · [Bean factories and configuration](spring-beans.md) · Next · [Typed configuration properties](spring-properties.md)
