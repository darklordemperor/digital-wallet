# Kafka brokers and KRaft controllers

**English** · [ภาษาไทย](../../th/concepts/kafka-kraft.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Kafka operations

## What is the difference between running one Kafka node and three?

A broker stores records and serves clients. A controller coordinates metadata such as partition leadership. The wallet’s Compose configurations run both roles on each Kafka node using KRaft. There is no separate ZooKeeper service.

```mermaid
flowchart TD
    N0["Base Compose"] --> N1["One broker and controller"]
    N2["Optional cluster overlay"] --> N3["Three combined nodes"] --> N4["Controller majority of two"]
    N3 --> N5["Partition leaders and replicas"]
```

## How the wallet implements it

[docker-compose.yml · L78–91](../../../docker-compose.yml#L78-L91)

```yaml
KAFKA_NODE_ID: 1
KAFKA_PROCESS_ROLES: broker,controller
# PLAINTEXT (localhost:9092) is for apps on the host; INTERNAL (kafka:29092) for containers on this network.
KAFKA_LISTENERS: PLAINTEXT://:9092,INTERNAL://:29092,CONTROLLER://:9093
KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092,INTERNAL://kafka:29092
KAFKA_INTER_BROKER_LISTENER_NAME: PLAINTEXT
KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,INTERNAL:PLAINTEXT
KAFKA_CONTROLLER_QUORUM_VOTERS: 1@localhost:9093
KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 1
KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 1
KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS: 0
KAFKA_NUM_PARTITIONS: 3
```

The base node has ID 1 and is the only controller voter. The listeners distinguish host clients, container clients and controller traffic. A single node is convenient for development but has no peer to take over when it stops.

[docker-compose.kafka-cluster.yml · L14–26](../../../docker-compose.kafka-cluster.yml#L14-L26)

```yaml
x-broker-environment: &broker-environment
  KAFKA_PROCESS_ROLES: broker,controller
  KAFKA_LISTENERS: INTERNAL://:29092,CONTROLLER://:9093
  KAFKA_INTER_BROKER_LISTENER_NAME: INTERNAL
  KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
  KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: CONTROLLER:PLAINTEXT,INTERNAL:PLAINTEXT
  # The three elect a leader among themselves; two of them must be up.
  KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093,2@kafka-2:9093,3@kafka-3:9093
  KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 3
  KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR: 3
  KAFKA_TRANSACTION_STATE_LOG_MIN_ISR: 2
  KAFKA_DEFAULT_REPLICATION_FACTOR: 3
  KAFKA_MIN_INSYNC_REPLICAS: 2
```

The overlay configures three voter addresses and internal broker communication. Two available voters can maintain a controller majority. This metadata quorum is distinct from the number of in-sync data copies required for writes.

## What to check

Use [the overlay](../../../docker-compose.kafka-cluster.yml) with container clients. It resets the host broker ports and advertises Compose names. Three containers on the same computer can demonstrate a broker failure but still share one host failure domain.

---

Previous · [SPA fallback and browser caching](spa-routing.md) · Next · [Kafka partitions, keys and ordering](kafka-partitions.md)
