# Prometheus metrics

**English** · [ภาษาไทย](../../th/concepts/prometheus.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Related · [Prometheus target discovery](prometheus-discovery.md)

## How can we spot a queue that has stopped moving?

The outbox can contain many fresh messages or one very old message. A count measures volume. The age of the oldest pending event measures delay. Reading both helps distinguish a temporary burst from a persistent problem.

```mermaid
flowchart TD
    N0["Unpublished rows"] --> N1["Micrometer gauges"] --> N2["Actuator endpoint"] --> N3["Prometheus samples"] --> N4["Time series"]
```

## How the wallet implements it

[OutboxMetrics.java · L32–39](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/OutboxMetrics.java#L32-L39)

```java
private static double oldestPendingAgeSeconds(JdbcClient jdbcClient) {
    Double age = jdbcClient.sql("""
                    SELECT COALESCE(EXTRACT(EPOCH FROM (NOW() - MIN(created_at))), 0)::float8
                    FROM shared.outbox_events
                    WHERE published_at IS NULL
                    """).query(Double.class).single();
    return age == null ? 0 : age;
}
```

The gauge query finds the earliest unpublished row and subtracts its creation time from the current time. It returns zero for an empty queue. Published rows no longer contribute.

[prometheus.yml · L25–31](../../../infra/prometheus/prometheus.yml#L25-L31)

```yaml
- job_name: digital-wallet-backend
  metrics_path: /actuator/prometheus
  static_configs:
    # Backend on the host. The instances in docker-compose (--profile app) are found below.
    - targets: ["host.docker.internal:8080"]
      labels:
        environment: local-dev
```

Prometheus pulls metrics from the backend actuator endpoint. The shown target is a host process. The same file also handles Compose discovery. The metric name for age in seconds is `wallet_outbox_oldest_pending_age_seconds`.

## What to check

For [CDC publication](change-data-capture.md), inspect [slot lag](replication-slots.md) because CDC rows bypass the pending set. For the application publisher, compare `wallet_outbox_oldest_pending_age_seconds` with `wallet_outbox_pending`. A missing series could mean the scrape failed. Check the target before interpreting an empty panel as zero backlog.

---

Previous · [Server-Sent Events](sse.md) · Next · [Grafana Alloy log collection](alloy.md)
