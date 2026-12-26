# Docker Compose networking

**English** · [ภาษาไทย](../../th/concepts/docker-compose.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Infrastructure and delivery

## Why does Kafka use two addresses on one computer?

An application launched from the desktop and an application running in a container see different networks. Within a container, localhost points back to that container. Compose services can instead address one another by service name.

```mermaid
flowchart TD
    N0["Host application"] --> N1["localhost port 9092"] --> N2["Kafka"]
    N3["Backend container"] --> N4["kafka port 29092"] --> N2
    N5["Notification container"] --> N4
```

## How the wallet implements it

[docker-compose.yml · L80–82](../../../docker-compose.yml#L80-L82)

```yaml
# PLAINTEXT (localhost:9092) is for apps on the host; INTERNAL (kafka:29092) for containers on this network.
KAFKA_LISTENERS: PLAINTEXT://:9092,INTERNAL://:29092,CONTROLLER://:9093
KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://localhost:9092,INTERNAL://kafka:29092
```

Kafka tells clients where to reconnect when they request broker metadata. The advertised address must be reachable from the client’s network. A reachable bootstrap port alone does not prove that the returned address works.

[docker-compose.yml · L128](../../../docker-compose.yml#L128)

```yaml
KAFKA_BOOTSTRAP_SERVERS: kafka:29092
```

The backend container uses the internal listener. Its database hostname is postgres, while the notification service uses notification-postgres. Separate databases let each service own its schema and migrations.

## What to check

Compare the [system overview](../../architecture/system-overview.svg) with the Compose file. For a connection failure, locate the client process first, then check which hostname and port that process can reach.

---

Previous · [Cursor pagination](cursor-pagination.md) · Next · [Transactional outbox](outbox.md)
