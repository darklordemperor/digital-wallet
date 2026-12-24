# Outbox publisher coordination

**English** · [ภาษาไทย](../../th/concepts/publisher-coordination.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Kafka operations

## What stops multiple backend instances from publishing the same batch at once?

Each backend can notice new events. Before claiming work, a publisher tries to acquire a shared PostgreSQL advisory lock. The lock names a job instead of a wallet row. Only the instance that acquires it continues with this transaction.

```mermaid
flowchart TD
    N0["Two instances wake"] --> N1["Try transaction advisory lock"]
    N1 --> N2["Busy"] --> N3["Return without sending"]
    N1 --> N4["Acquired"] --> N5["Claim batch"] --> N6["Publish and mark"] --> N7["Transaction ends"]
```

## How the wallet implements it

[JdbcOutboxEventRepository.java · L72–79](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L72-L79)

```java
@Override
public boolean tryBecomePublisher() {
    return jdbcClient
            .sql("SELECT pg_try_advisory_xact_lock(:key)")
            .param("key", PUBLISHER_LOCK)
            .query(Boolean.class)
            .single();
}
```

The try-lock query returns a Boolean. A competing publisher does not need to wait for its peer to finish. The transaction-scoped lock is released when the transaction ends, including rollback.

[OutboxEventPublisher.java · L58–65](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L58-L65)

```java
@Transactional
public int publishPendingEvents() {
    if (!outboxEventRepository.tryBecomePublisher()) {
        return BUSY;
    }
    List<OutboxEvent> batch = outboxEventRepository.claimUnpublishedBatch(BATCH_SIZE);
    List<CompletableFuture<?>> confirmations = new ArrayList<>();
    List<UUID> published = new ArrayList<>();
```

The publisher checks the lock before it claims rows. The [outbox pump](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxPump.java#L47-L63) wakes after committed writes and also polls, so a later run can pick up work after a restart or a missed signal.

## What to check

This lock prevents overlapping publishers but cannot make a Kafka acknowledgement and a database commit atomic. A failure between them can cause another delivery. See [consumer deduplication](deduplication.md).

---

Previous · [Consumer offsets and reassignment](kafka-offsets.md) · Next · [Event retention and bounded cleanup](event-retention.md)
