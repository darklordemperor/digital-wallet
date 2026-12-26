# Compose profiles and overlays

**English** · [ภาษาไทย](../../th/concepts/compose-profiles.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Docker and runtime operations

## Which containers do I need for a given exercise?

The base file lets developers run the Java and Angular processes on the host while keeping infrastructure in Docker. Profiles select groups of extra services. Overlay files supply additional definitions or replace settings for a particular exercise.

```mermaid
flowchart TD
    N0["Base Compose"] --> N1["PostgreSQL databases and Kafka and Redis"]
    N0 --> N2["App profile"] --> N3["Backend and notification and frontend"]
    N0 --> N4["Observability profile"] --> N5["Monitoring services"]
    N0 --> N6["Extra Compose file"] --> N7["Modified configuration"]
```

## How the wallet implements it

[docker-compose.yml · L115–123](../../../docker-compose.yml#L115-L123)

```yaml
backend:
  profiles: ["app"]
  build: ./backend
  # No container_name: there can be several, which share the work through the database, Kafka and Redis.
  # They need the same JWT_PRIVATE_KEY. New version without an outage: scripts/rolling-update.ps1.
  deploy:
    replicas: ${BACKEND_REPLICAS:-1}
  # After SIGTERM it takes no new requests and ends the current ones (at most 30 s) before it is killed.
  stop_grace_period: 40s
```

The backend belongs to the app profile. The default replica count is one, and the service has no fixed container name so Compose can run more copies. The notification and frontend services also share the profile.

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

The Kafka overlay replaces the broker bootstrap list for both Java services and sets the requested replication factor to three. It also declares the extra broker health dependencies. This change needs the overlay file, even when the app profile is already active.

## What to check

From the repository root compare `docker compose config --services` with `docker compose -f docker-compose.yml -f docker-compose.kafka-cluster.yml --profile app config --services`. These commands inspect the model without starting or replacing services.

---

Previous · [Docker multi-stage builds](docker-images.md) · Next · [Docker volumes and database isolation](docker-volumes.md)
