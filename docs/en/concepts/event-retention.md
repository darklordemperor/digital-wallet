# Event retention and bounded cleanup

**English** · [ภาษาไทย](../../th/concepts/event-retention.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Kafka operations

## How long does a sent message stay in the system?

There are multiple copies with separate lifetimes. PostgreSQL holds an outbox row so work can survive a broker outage. Kafka holds delivered records for consumers. The notification database separately owns inbox items. Removing one copy does not remove the others.

```mermaid
flowchart TD
    N0["Committed event"] --> N1["Pending outbox"] --> N2["Kafka record"]
    N1 --> N3["Confirmed outbox row"] --> N4["Eligible for cleanup after cutoff"]
    N2 --> N5["Topic retention"]
    N2 --> N6["Inbox database"]
```

## How the wallet implements it

[JdbcOutboxEventRepository.java · L108–124](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/persistence/JdbcOutboxEventRepository.java#L108-L124)

```java
public int deletePublishedBefore(Instant cutoff, int limit) {
    // Unpublished rows (published_at IS NULL) never match, so pending events are never lost.
    return jdbcClient
            .sql("""
                    DELETE FROM shared.outbox_events
                    WHERE id IN (
                        SELECT id
                        FROM shared.outbox_events
                        WHERE published_at < :cutoff
                        ORDER BY published_at ASC
                        LIMIT :limit
                        FOR UPDATE SKIP LOCKED
                    )
                    """)
            .param("cutoff", OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC))
            .param("limit", limit)
            .update();
```

In [CDC mode](outbox-routing.md) the timestamp is set at insertion, so cleanup eligibility alone cannot prove delivery. The delete selects a limited batch of published rows before the cutoff. Pending rows have a null publication time and are excluded. SKIP LOCKED lets the cleanup avoid busy rows. The [outbox settings](../../../backend/src/main/resources/application.yml#L126-L133) default to seven days and a scheduled cleanup.

[KafkaConfig.java · L41–48](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L41-L48)

```java
topic(NOTIFICATION_REQUESTED_TOPIC, replicas).build(),
// Emails can hold one-time codes, which are useless after minutes: do not keep them for a week.
topic(EMAIL_REQUESTED_TOPIC, replicas)
        .config(
                TopicConfig.RETENTION_MS_CONFIG,
                String.valueOf(Duration.ofDays(1).toMillis()))
        .build(),
topic(TRANSFER_COMPLETED_TOPIC, replicas).build(),
```

The backend requests a one-day retention setting specifically for the email-request topic. This setting is separate from the validity of an approval code, the lifetime of other topics and the contents of the mock mailbox.

## What to check

Compare [the batch loop](../../../backend/src/main/java/com/example/wallet/shared/application/usecase/BatchDelete.java#L12-L25) with the deletion query. Small commits reduce the time spent holding locks. Neither a retention setting nor the cleanup schedule guarantees an exact deletion instant.

---

Previous · [Outbox publisher coordination](publisher-coordination.md) · Next · [Logical backups with pg_dump](logical-backups.md)
