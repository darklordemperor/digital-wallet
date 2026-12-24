# Infrastructure exporters

**English** · [ภาษาไทย](../../th/concepts/prometheus-exporters.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Metrics and dashboards

## Is the database down or did monitoring lose contact?

An exporter reads a dependency and exposes measurements for Prometheus. This adds a second connection to investigate. Prometheus can reach the exporter while the exporter cannot reach PostgreSQL.

```mermaid
flowchart TD
    N0["Prometheus"] --> N1["PostgreSQL exporter"] --> N2["Wallet database"]
    N0 --> N3["Notification exporter"] --> N4["Notification database"]
    N0 --> N5["Kafka exporter"] --> N6["Kafka"]
    N0 --> N7["Redis exporter"] --> N8["Redis"]
```

## How the wallet implements it

[exporters.jobs.yml · L1–14](../../../infra/prometheus/monitoring/exporters.jobs.yml#L1-L14)

```yaml
scrape_configs:
  - job_name: wallet-postgres
    static_configs:
      # "server" is also the name of the database on it.
      - targets: ["postgres-exporter:9187"]
        labels: {server: wallet}
      - targets: ["notification-postgres-exporter:9187"]
        labels: {server: notification}
  - job_name: wallet-kafka
    static_configs:
      - targets: ["kafka-exporter:9308"]
  - job_name: wallet-redis
    static_configs:
      - targets: ["redis-exporter:9121"]
```

The [monitoring overlay](../../../docker-compose.monitoring.yml) adds these targets. The two database targets carry a server label so a problem in the notification database can be distinguished from one in the wallet database.

[dependencies.rules.yml · L4–9](../../../infra/prometheus/monitoring/dependencies.rules.yml#L4-L9)

```yaml
- alert: PostgreSQLDown
  expr: up{job="wallet-postgres"} == 0 or pg_up == 0 or absent(pg_up)
  for: 1m
  labels: {severity: critical}
  annotations:
    summary: "PostgreSQL or its exporter is unavailable: {{ $labels.server }}"
```

The `PostgreSQLDown` rule checks failed scrapes, a failed database probe and absence of the entire `pg_up` series. It waits one minute. The absent check is global, so a remaining series can keep that branch false when a single target disappears.

## What to check

Compare the exporter target with its `pg_up` reading and server label. If both are missing, check that the overlay and corresponding job file are loaded before concluding that the database stopped.

---

Previous · [Prometheus target discovery](prometheus-discovery.md) · Next · [HTTP histograms and p95 latency](http-histograms.md)
