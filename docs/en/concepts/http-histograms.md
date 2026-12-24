# HTTP histograms and p95 latency

**English** · [ภาษาไทย](../../th/concepts/http-histograms.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Metrics and dashboards

## Can a small group of customers be waiting even if the average looks fine?

A histogram counts requests at a series of duration boundaries. The 95th percentile estimates the duration at or below which 95% of requests finish. A slower group can be visible here even when most requests finish quickly.

```mermaid
flowchart TD
    N0["HTTP durations"] --> N1["Cumulative buckets"] --> N2["Five minute rates"] --> N3["Sum by upper bound"] --> N4["Estimate p95"] --> N5["Evaluate warning"]
```

## How the wallet implements it

[application.yml · L93–100](../../../backend/src/main/resources/application.yml#L93-L100)

```yaml
metrics:
  distribution:
    # Histogram buckets for http.server.requests so the Grafana p95 panel and HighP95Latency alert work.
    percentiles-histogram:
      http.server.requests: true
    # An exact bucket for the latency objective in infra/prometheus/slo/slo.rules.yml.
    slo:
      http.server.requests: 500ms
```

The backend enables histogram buckets for HTTP requests. It also sets a boundary at exactly 500 milliseconds so the transfer objective can count requests at or below that duration without estimating a percentile.

[alerts.yml · L148–154](../../../infra/prometheus/alerts.yml#L148-L154)

```yaml
- alert: HighP95Latency
  expr: histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket[5m]))) > 1
  for: 10m
  labels:
    severity: warning
  annotations:
    summary: "p95 HTTP latency above 1s"
```

The query computes rates over five minutes and combines buckets with the same upper bound, `le`. It estimates p95 across the matching HTTP series. The result must remain above one second for ten minutes to fire the warning. There is no transfer route filter in this expression.

## What to check

Compare the broad warning with the [transfer latency objective](transfer-slos.md). A slow unrelated endpoint can affect the warning. A transfer taking 700 ms can miss the objective even when the broad warning stays quiet.

---

Previous · [Infrastructure exporters](prometheus-exporters.md) · Next · [Structured logging with ECS](structured-logging.md)
