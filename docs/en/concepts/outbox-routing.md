# Outbox publication filters

**English** · [ภาษาไทย](../../th/concepts/outbox-routing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Publication and change data capture

## How can two backend versions send events through different publishers?

During a rollout one process may use app mode while another uses CDC. Both write the same table. The value of `published_at` at insertion selects which path owns each new row. A timestamp alone cannot establish that Kafka received a CDC message.

```mermaid
flowchart TD
    N0["Outbox insert"] --> N1["Null timestamp"] --> N2["Application claims row"] --> N3["Confirm and update timestamp"]
    N0 --> N4["Timestamp already set"] --> N5["Publication accepts insert"] --> N6["Debezium"]
    N3 --> N7["Update excluded from publication"]
```

## How the wallet implements it

[JdbcOutboxEventRepository.java · L48–55](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L48-L55)

```java
OutboxEvent event = jdbcClient
        .sql("""
                INSERT INTO shared.outbox_events
                    (aggregate_type, aggregate_id, event_type, payload, trace_parent, published_at)
                VALUES (:aggregateType, :aggregateId, :eventType, CAST(:payload AS jsonb), :traceParent,
                        CASE WHEN :sent THEN NOW() END)
                RETURNING id, aggregate_type, aggregate_id, event_type, payload::text,
                          published_at, created_at, trace_parent
```

The [mode switch](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L39-L43) controls the sent parameter. App inserts leave the timestamp null. CDC inserts assign the current database time. Only app inserts [wake the application worker](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L63-L68).

[V26__outbox_publication.sql · L6–7](../../../backend/src/main/resources/db/migration/V26__outbox_publication.sql#L6-L7)

```sql
CREATE PUBLICATION wallet_outbox FOR TABLE shared.outbox_events WHERE (published_at IS NOT NULL)
    WITH (publish = 'insert');
```

Migration V26 publishes inserts with a non-null timestamp. The later update that marks an application send complete cannot enter this insert-only publication. The filter separates publisher responsibility for a row, while retries within either path can still produce duplicates.

## What to check

Compare a committed CDC insert, a rolled-back CDC insert and an app insert followed by an update. Only the first belongs to the publication. A healthy [outbox gauge](prometheus.md) can coexist with a stalled connector.

---

Previous · [Change data capture with Debezium](change-data-capture.md) · Next · [Logical replication slots and WAL lag](replication-slots.md)
