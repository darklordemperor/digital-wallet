# Grafana dashboards and Explore

**English** · [ภาษาไทย](../../th/concepts/grafana.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Related · [HTTP histograms and p95 latency](http-histograms.md)

## How can one screen connect a chart, logs and a trace?

Grafana queries separate data sources. A dashboard can reveal when latency increased. Explore lets an operator narrow that time range, inspect logs and follow a trace without copying IDs between tools.

```mermaid
flowchart TD
    N0["Prometheus"] --> N1["Grafana dashboard"] --> N2["Choose time range"] --> N3["Explore logs"]
    N4["Loki"] --> N3 --> N5["Open trace"]
    N6["Jaeger"] --> N5 --> N7["Related logs"]
```

## How the wallet implements it

[dashboards.yml · L3–11](../../../infra/grafana/provisioning/dashboards/dashboards.yml#L3-L11)

```yaml
providers:
  - name: Digital Wallet Dashboards
    orgId: 1
    folder: Digital Wallet
    type: file
    disableDeletion: false
    editable: true
    options:
      path: /var/lib/grafana/dashboards
```

The file provider loads dashboards into the Digital Wallet folder. Compose mounts repository dashboard definitions at the configured path. A local screen edit alone does not update those source files.

[jaeger.yml · L9–15](../../../infra/grafana/provisioning/datasources/jaeger.yml#L9-L15)

```yaml
jsonData:
  tracesToLogsV2:
    datasourceUid: wallet-loki
    spanStartTimeShift: '-30s'
    spanEndTimeShift: '30s'
    customQuery: true
    query: '{service=~"frontend|backend|notification"} |= "$${__span.traceId}"'
```

The Jaeger data source links back to Loki. The query includes frontend, backend and notification logs and expands the time window by 30 seconds on either side. This helps find nearby records from the same trace.

## What to check

Use [the monitoring walkthrough](../../observability/p1.md) to open a trace from a structured log, then return to the related logs. A broken link can indicate a data source UID mismatch even when both stores contain data.

---

Previous · [Jaeger and distributed tracing](jaeger.md) · Next · [Alert rules and Alertmanager](alertmanager.md)
