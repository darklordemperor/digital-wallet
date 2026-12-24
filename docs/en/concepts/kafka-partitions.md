# Kafka partitions, keys and ordering

**English** · [ภาษาไทย](../../th/concepts/kafka-partitions.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Kafka operations

## Do two payments from the same wallet always arrive in order?

A topic is split into partitions. Consumers work through records in partition order. The publisher’s key influences the partition selected for a message, so the meaning of the key matters as much as the number of partitions.

```mermaid
flowchart TD
    N0["Transfer T1"] --> N1["Aggregate key T1"] --> N2["Partition selected by producer"]
    N3["Transfer T2"] --> N4["Aggregate key T2"] --> N5["Possibly another partition"]
    N2 --> N6["Worker for that partition"]
    N5 --> N7["Another worker"]
```

## How the wallet implements it

[OutboxEventPublisher.java · L94–97](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L94-L97)

```java
private CompletableFuture<?> send(OutboxEvent event) throws Exception {
    ProducerRecord<String, String> record =
            new ProducerRecord<>(event.eventType(), event.aggregateId().toString(), event.payloadJson());
    record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
```

The topic comes from the event type. The aggregate ID becomes the message key. The separate event ID travels in a header for deduplication. [TransferUseCase](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L240) uses the transfer ID as the aggregate ID, so two payments from the same wallet can have different keys.

[KafkaConfig.java · L59–64](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L59-L64)

```java
private static TopicBuilder topic(String name, int replicas) {
    return TopicBuilder.name(name)
            .partitions(3)
            .replicas(replicas)
            .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(Math.max(1, replicas - 1)));
}
```

The backend topic builder requests three partitions. One consumer group can distribute a given topic’s partitions across up to three active consumers at a time. Replication changes the number of copies, not the number of independent partitions.

## What to check

Compare [the daily upsert](upserts.md) with the authoritative [wallet transaction](transactions.md). Reporting can process different transfers concurrently. The ledger must enforce spending rules before any event is sent.

---

Previous · [Kafka brokers and KRaft controllers](kafka-kraft.md) · Next · [Kafka replication and in-sync replicas](kafka-replication.md)
