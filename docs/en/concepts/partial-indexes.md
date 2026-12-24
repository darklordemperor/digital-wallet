# Partial indexes and pending work

**English** · [ภาษาไทย](../../th/concepts/partial-indexes.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## Why keep an index just for events that have not been sent?

An outbox may contain many published events and few pending ones. The publisher repeatedly asks for the oldest pending work. PostgreSQL can maintain a smaller index containing just the rows that satisfy that condition.

```mermaid
flowchart TD
    N0["New event with no publication time"] --> N1["Pending index"] --> N2["Read oldest batch"] --> N3["Kafka confirmation"] --> N4["Set publication time"] --> N5["Leaves pending index"]
```

## How the wallet implements it

[V1__init.sql · L125–127](../../../backend/src/main/resources/db/migration/V1__init.sql#L125-L127)

```sql
CREATE INDEX idx_outbox_events_unpublished
    ON outbox_events (created_at ASC)
    WHERE published_at IS NULL;
```

The predicate limits index membership to unpublished rows. Updating the publication timestamp removes the row from this index. The row stays in the table until a separate cleanup process removes it.

[JdbcOutboxEventRepository.java · L82–93](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L82-L93)

```java
public List<OutboxEvent> claimUnpublishedBatch(int limit) {
    return jdbcClient
            .sql("""
                    SELECT id, aggregate_type, aggregate_id, event_type, payload::text,
                           published_at, created_at, trace_parent
                    FROM shared.outbox_events
                    WHERE published_at IS NULL
                    ORDER BY created_at ASC
                    LIMIT :limit
                    FOR UPDATE SKIP LOCKED
                    """)
            .param("limit", limit)
```

The repository repeats the predicate, requests ascending creation time and limits the batch. The locking clause skips rows held by other transactions. It serves a different purpose from the index, which helps locate work.

## What to check

Compare [the active schedule index](../../../backend/src/main/resources/db/migration/V4__scheduled_transfers.sql#L28-L29) with [the unread inbox index](../../../notification-service/src/main/resources/db/migration/V1__inbox_and_mailbox.sql#L15-L18). Each supports one subset. An all-history report needs a different access path.

---

Previous · [Composite indexes for transaction history](indexing.md) · Next · [JdbcClient and bound SQL parameters](jdbc.md)
