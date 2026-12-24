# JSONB and relational event metadata

**English** · [ภาษาไทย](../../th/concepts/jsonb.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## Why is part of an outbox row JSON and the rest ordinary columns?

Different messages need different fields. A completed transfer and an email request can share one publication queue without sharing the same body. The publisher still needs a consistent way to identify, sort and mark each event.

```mermaid
flowchart TD
    N0["Typed event data"] --> N1["JSON payload"] --> N2["Outbox row"]
    N3["Event ID and timestamps"] --> N2
    N2 --> N4["Read payload as text"] --> N5["Kafka record"]
```

## How the wallet implements it

[V1__init.sql · L115–123](../../../backend/src/main/resources/db/migration/V1__init.sql#L115-L123)

```sql
CREATE TABLE outbox_events (
    id             UUID         PRIMARY KEY DEFAULT uuidv7(),
    aggregate_type VARCHAR(50)  NOT NULL,
    aggregate_id   UUID         NOT NULL,
    event_type     VARCHAR(100) NOT NULL,
    payload        JSONB        NOT NULL,
    published_at   TIMESTAMPTZ,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
```

The initial table stores the event type, aggregate identity and timestamps as named columns. The JSONB payload contains event-specific data. The pending-work query can filter by publication time without inspecting each message body.

[JdbcOutboxEventRepository.java · L48–65](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L48-L65)

```java
OutboxEvent event = jdbcClient
        .sql("""
                INSERT INTO shared.outbox_events
                    (aggregate_type, aggregate_id, event_type, payload, trace_parent, published_at)
                VALUES (:aggregateType, :aggregateId, :eventType, CAST(:payload AS jsonb), :traceParent,
                        CASE WHEN :sent THEN NOW() END)
                RETURNING id, aggregate_type, aggregate_id, event_type, payload::text,
                          published_at, created_at, trace_parent
                """)
        .param("aggregateType", aggregateType)
        .param("aggregateId", aggregateId)
        .param("eventType", eventType)
        .param("payload", payloadJson)
        .param("traceParent", traceContextCodec.currentTraceParent())
        // Debezium reads the insert from PostgreSQL's log. For this application the work is done then.
        .param("sent", sentFromTheLog)
        .query(this::mapOutboxEvent)
        .single();
```

The JDBC adapter binds the serialized payload and casts it to JSONB. RETURNING supplies the generated identity and timestamps in the same statement. The adapter reads the database JSON as text for the event model. The `sent` parameter sets the publication timestamp during insertion in log-based mode. In the default application mode the timestamp stays null until publication.

## What to check

A valid JSON document can still have the wrong business fields. Read [the event contract tests](event-contracts.md) to see where the required fields and monetary representation are checked.

---

Previous · [JdbcClient and bound SQL parameters](jdbc.md) · Next · [PostgreSQL upserts for daily summaries](upserts.md)
