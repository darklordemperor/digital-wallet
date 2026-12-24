# Service discovery and load balancing

**English** · [ภาษาไทย](../../th/concepts/nginx-balancing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · nginx and browser delivery

## How does nginx learn about another application instance?

Compose service names can resolve to several container addresses. nginx keeps an upstream group for each Java service. It uses Docker DNS to refresh the group and chooses among peers using active connections.

```mermaid
flowchart TD
    N0["Compose service names"] --> N1["Docker DNS"] --> N2["nginx upstream group"] --> N3["Least connections"]
    N3 --> N4["Instance A"]
    N3 --> N5["Instance B"]
```

## How the wallet implements it

[nginx-upstreams.conf · L1–12](../../../frontend/nginx-upstreams.conf#L1-L12)

```nginx
# All instances of the two applications. "resolve" asks Docker's DNS again, so new instances join without a reload.
resolver 127.0.0.11 valid=5s ipv6=off;
upstream backend {
    zone backend 64k;
    least_conn;
    server backend:8080 resolve;
}
upstream notification {
    zone notification 64k;
    least_conn;
    server notification:8090 resolve;
}
```

The configured resolver refresh interval is five seconds. Each upstream has a shared zone and uses least_conn. A new address can be discovered without editing the nginx file. The selected peer is based on connections, so consecutive requests may reach different instances.

[docker-compose.yml · L133–141](../../../docker-compose.yml#L133-L141)

```yaml
notification:
  profiles: ["app"]
  build: ./notification-service
  # No container_name: there can be several. Kafka shares its three partitions between them, so more than three
  # do not help. Another number without a restart: docker compose --profile app up -d --scale notification=3
  deploy:
    replicas: ${NOTIFICATION_REPLICAS:-1}
  environment:
    DB_URL: jdbc:postgresql://notification-postgres:5432/notification
```

The notification replica count defaults to one. More instances can own browser connections. Kafka still has a separate partition-based limit on how many instances can actively consume a single topic in one group.

## What to check

Compare [Redis live updates](redis.md) with [Kafka partitioning](kafka-partitions.md). The browser connection and the Kafka delivery can land on different instances. DNS discovery alone cannot deliver a live update across them.

---

Previous · [nginx reverse proxy](nginx-proxy.md) · Next · [Proxying Server-Sent Events](nginx-streaming.md)
