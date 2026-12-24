# Prometheus target discovery

**English** · [ภาษาไทย](../../th/concepts/prometheus-discovery.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Metrics and dashboards

## How does monitoring find a second backend instance?

Prometheus needs an address for each process it measures. The local configuration covers a developer running Java on the host and one or more backend containers. A target is an address to scrape, even when nothing is listening there.

```mermaid
flowchart TD
    N0["Host address"] --> N1["Backend scrape job"]
    N2["Docker DNS"] --> N3["Container addresses"] --> N1
    N1 --> N4["One sample stream per target"]
```

## How the wallet implements it

[prometheus.yml · L24–31](../../../infra/prometheus/prometheus.yml#L24-L31)

```yaml
scrape_configs:
  - job_name: digital-wallet-backend
    metrics_path: /actuator/prometheus
    static_configs:
      # Backend on the host. The instances in docker-compose (--profile app) are found below.
      - targets: ["host.docker.internal:8080"]
        labels:
          environment: local-dev
```

The static address uses the host bridge and port 8080. The scraper reads the Actuator Prometheus endpoint and labels the host target `local-dev`. A developer running only the container stack can see a down host target alongside healthy containers.

[prometheus.yml · L32–42](../../../infra/prometheus/prometheus.yml#L32-L42)

```yaml
# One target per running instance.
dns_sd_configs:
  - names: ["backend"]
    type: A
    port: 8080
    refresh_interval: 15s
relabel_configs:
  - source_labels: [__meta_dns_name]
    regex: backend
    target_label: environment
    replacement: docker
```

The DNS discovery block refreshes backend addresses every 15 seconds. Each address receives its own target. This lets an operator inspect individual instances even when nginx distributes customer requests across them.

## What to check

Open the Targets view and compare the instance and environment labels before interpreting a zero in the `up` metric. Check the matching [notification job](../../../infra/prometheus/prometheus.yml#L43-L53) for its separate port.

---

Previous · [Gauges and freshness](metric-gauges.md) · Next · [Infrastructure exporters](prometheus-exporters.md)
