# PromQL and recording rules

**English** · [ภาษาไทย](../../th/concepts/prometheus-recording-rules.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Service levels and alerts

## How does a counter become a percentage on a dashboard?

An HTTP counter accumulates requests over time. A recording rule periodically runs a query and stores its result as a named time series. Other rules can reuse that result for a chart or alert.

```mermaid
flowchart TD
    N0["Transfer counters"] --> N1["Five minute rates"] --> N2["Combine matching series"] --> N3["Bad request rate"] --> N4["Divide by all transfer traffic"] --> N5["Recorded error ratio"]
```

## How the wallet implements it

[slo.rules.yml · L17–25](../../../infra/prometheus/slo/slo.rules.yml#L17-L25)

```yaml
- record: slo:bad_requests:rate5m
  labels: {slo: transfer-availability}
  expr: |
    sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status=~"5.."}[5m])) or 0 * sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[5m]))
- record: slo:error_ratio:rate5m
  labels: {slo: transfer-availability}
  expr: |
    slo:bad_requests:rate5m{slo="transfer-availability"}
      / on () group_left () sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[5m]))
```

The first rule uses `rate` over five minutes to estimate server errors per second. If the error series is absent but traffic exists, the fallback provides a matching zero. The next rule divides by the total transfer rate and keeps the objective label.

[slo.test.yml · L13–19](../../../infra/prometheus/slo/slo.test.yml#L13-L19)

```yaml
promql_expr_test:
  - expr: slo:error_ratio:rate5m{slo="transfer-availability"}
    eval_time: 75m
    exp_samples: [{labels: 'slo:error_ratio:rate5m{slo="transfer-availability"}', value: 0.05}]
  - expr: slo:error_ratio:rate5m{slo="transfer-latency"}
    eval_time: 75m
    exp_samples: [{labels: 'slo:error_ratio:rate5m{slo="transfer-latency"}', value: 0}]
```

The fixture evaluates the stored ratios at minute 75. In that window 5% of requests return a server error, while the remaining requests are fast. A ratio of 0.05 becomes 5% in percentage display units.

## What to check

Read [the simulated input series](../../../infra/prometheus/slo/slo.test.yml#L4-L12). Compare no error samples during active traffic with no traffic at all. A missing or zero denominator cannot establish a healthy success percentage.

---

Previous · [Distributed tracing across the outbox and Kafka](trace-propagation.md) · Next · [Transfer service level objectives](transfer-slos.md)
