# Scheduled polling and worker coordination

**English** · [ภาษาไทย](../../th/concepts/spring-scheduling.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Background work

## What if the process stops just after a payment commits?

An immediate signal is useful for speed, but the durable event is already in `PostgreSQL`. A regular poll gives the application publisher another opportunity to find pending work after startup or a missed signal.

```mermaid
flowchart TD
    N0["Scheduled poll"] --> N1["Wake worker"]
    N2["Commit signal"] --> N1
    N1 --> N3["Already queued"] --> N4["Reuse pending run"]
    N1 --> N5["Queue available"] --> N6["Submit drain task"] --> N7["Read pending events"]
```

## How the wallet implements it

[KafkaConfig.java · L22–24](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L22-L24)

```java
@Configuration
@EnableScheduling
public class KafkaConfig {
```

`@EnableScheduling` enables discovery of scheduled methods in this application context. It does not elect a single instance across machines. Every running backend can have a local scheduler.

[OutboxPump.java · L60–70](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L60-L70)

```java
@Scheduled(fixedDelayString = "${wallet.outbox.poll-delay-ms:1000}")
void poll() {
    wake();
}

/** Many commits at once need only one more run after the current one. */
private void wake() {
    if (!executor.isShutdown() && runQueued.compareAndSet(false, true)) {
        executor.execute(this::drain);
    }
}
```

The default delay is 1,000 milliseconds after poll returns. The method queues work and can finish before publication completes. The atomic flag combines overlapping wakeups while a task is queued. The worker clears it when a drain begins so another run can queue during the current one.

## What to check

Read [the drain loop](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L76-L94) and compare it with [publisher coordination](publisher-coordination.md). The executor serializes local work. A database lock coordinates publishers across instances.

---

Previous · [Transaction completion callbacks](transaction-callbacks.md) · Next · [Micrometer counters and summaries](micrometer.md)
