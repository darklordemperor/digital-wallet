# Consumer offsets and reassignment

**English** · [ภาษาไทย](../../th/concepts/kafka-offsets.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Kafka operations

## How can another notification instance continue after one stops?

A consumer group tracks its position in each partition using offsets. Another instance can take over assigned partitions when a member disappears. The group’s saved position and the inbox database’s record of handled events serve different purposes.

```mermaid
flowchart TD
    N0["Consumer stops"] --> N1["Group reassigns partition"] --> N2["Check stored offset"]
    N2 --> N3["Usable offset"] --> N4["Resume delivery"]
    N2 --> N5["No usable offset"] --> N6["Earliest retained record"]
    N4 --> N7["Check event identity"]
    N6 --> N7
```

## How the wallet implements it

[application.yml · L36–44](../../../notification-service/src/main/resources/application.yml#L36-L44)

```yaml
kafka:
  bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:localhost:9092}
  consumer:
    auto-offset-reset: earliest
    properties:
      # Default 45 s. If an instance dies, others take over its events after this time, and users wait for codes.
      session.timeout.ms: 15000
    key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
    value-deserializer: org.apache.kafka.common.serialization.StringDeserializer
```

The notification configuration requests earliest when no usable offset exists. It does not replay the entire topic on each restart. The configured session timeout is 15 seconds. Reassignment, startup and processing can add delay, so this is not a delivery deadline.

[V1__inbox_and_mailbox.sql · L32–38](../../../notification-service/src/main/resources/db/migration/V1__inbox_and_mailbox.sql#L32-L38)

```sql
-- Kafka delivers at least once: the id of every handled event, written in the same transaction as its effect.
CREATE TABLE notification.processed_events (
    consumer_group VARCHAR(100) NOT NULL,
    event_id       UUID         NOT NULL,
    processed_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    PRIMARY KEY (consumer_group, event_id)
);
```

The notification database records a consumer group and event ID together. If a record returns after the inbox transaction committed, that identity lets the service avoid writing it twice. Kafka offsets do not form part of a PostgreSQL dump.

## What to check

After a restore, compare the inbox state with consumer progress. A consumer can be caught up in Kafka while the restored database is older. Check [consumer lag](../../observability/runbook.md#kafkaconsumerlaghigh) and application records together.

---

Previous · [Kafka replication and in-sync replicas](kafka-replication.md) · Next · [Outbox publisher coordination](publisher-coordination.md)
