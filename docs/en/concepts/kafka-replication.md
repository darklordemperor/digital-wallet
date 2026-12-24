# Kafka replication and in-sync replicas

**English** · [ภาษาไทย](../../th/concepts/kafka-replication.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Kafka operations

## When can the cluster keep accepting events after a broker fails?

A partition has a leader and can have follower copies. The replication factor requests how many copies exist. The minimum in-sync replica count sets a lower bound for writes using all-replica acknowledgements. These numbers answer different questions.

```mermaid
flowchart TD
    N0["Three replicas requested"] --> N1["Check in-sync replicas"]
    N1 --> N2["Three in sync"] --> N3["All three acknowledge"]
    N1 --> N4["Two in sync"] --> N5["Both acknowledge"]
    N1 --> N6["Below minimum"] --> N7["Publication waits for recovery"]
```

## How the wallet implements it

[docker-compose.kafka-cluster.yml · L53–61](../../../docker-compose.kafka-cluster.yml#L53-L61)

```yaml
backend: &client
  environment:
    KAFKA_BOOTSTRAP_SERVERS: kafka:29092,kafka-2:29092,kafka-3:29092
    KAFKA_REPLICATION_FACTOR: 3
  depends_on:
    kafka-2: { condition: service_healthy }
    kafka-3: { condition: service_healthy }

notification: *client
```

The optional overlay supplies all three broker addresses to both applications and requests three replicas for new topics. The ordinary backend [default](../../../backend/src/main/resources/application.yml#L117-L119) is one. Changing the bootstrap list alone does not redistribute an existing topic.

[KafkaConfig.java · L41–46](../../../notification-service/src/main/java/com/example/notification/config/KafkaConfig.java#L41-L46)

```java
private static NewTopic topic(String name, int replicas) {
    // All but one replica must have an event before it counts as written: one broker can fail.
    TopicBuilder topic = TopicBuilder.name(name)
            .partitions(3)
            .replicas(replicas)
            .config(TopicConfig.MIN_IN_SYNC_REPLICAS_CONFIG, String.valueOf(Math.max(1, replicas - 1)));
```

The notification topic builder sets the minimum to the larger of one and the replica count minus one. The [backend topic builder](../../../backend/src/main/java/com/example/wallet/shared/config/KafkaConfig.java#L55-L64) follows the same policy. With three copies this gives a minimum of two. With all acknowledgements, every current in-sync replica must acknowledge.

## What to check

Verify the actual topic settings when reusing an environment. The files describe requested settings. The three-node exercise assumes freshly created topics and does not establish a measured failover time.

---

Previous · [Kafka partitions, keys and ordering](kafka-partitions.md) · Next · [Consumer offsets and reassignment](kafka-offsets.md)
