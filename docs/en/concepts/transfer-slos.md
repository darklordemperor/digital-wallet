# Transfer service level objectives

**English** · [ภาษาไทย](../../th/concepts/transfer-slos.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Service levels and alerts

## What counts as a fast, available transfer response?

An indicator measures what customers experienced. A service level objective sets a target for that indicator. Over 30 days the wallet targets 99.9% of transfer requests without a server error and 99% of those responses within 500 ms.

```mermaid
flowchart TD
    N0["Transfer POST"] --> N1["Server error"] --> N2["Availability miss"]
    N0 --> N3["Other status"] --> N4["Availability success"]
    N3 --> N5["At most 500 ms"] --> N6["Latency success"]
    N3 --> N7["Over 500 ms"] --> N8["Latency miss"]
```

## How the wallet implements it

[slo.rules.yml · L11–16](../../../infra/prometheus/slo/slo.rules.yml#L11-L16)

```yaml
- record: slo:error_budget:ratio
  labels: {slo: transfer-availability}
  expr: vector(0.001)
- record: slo:error_budget:ratio
  labels: {slo: transfer-latency}
  expr: vector(0.01)
```

The rules name the allowable bad fractions for each objective. Availability permits one server error per thousand requests. Latency permits one slow response per hundred eligible requests. An insufficient balance response can be a correct service outcome even though no money moved.

[slo.rules.yml · L80–88](../../../infra/prometheus/slo/slo.rules.yml#L80-L88)

```yaml
- record: slo:bad_requests:rate5m
  labels: {slo: transfer-latency}
  expr: |
    sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[5m])) - sum(rate(http_server_requests_seconds_bucket{uri="/api/v1/transfers",method="POST",status!~"5..",le="0.5"}[5m]))
- record: slo:error_ratio:rate5m
  labels: {slo: transfer-latency}
  expr: |
    slo:bad_requests:rate5m{slo="transfer-latency"}
      / on () group_left () sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[5m]))
```

This short-window indicator excludes 5xx from the latency calculation. It subtracts the rate inside the 0.5-second bucket from the eligible rate to count slow responses. A response at exactly 500 ms is included in the fast bucket.

## What to check

Classify a 400 returned in 700 ms and a 500 returned in 50 ms. The first costs latency budget only. The second costs availability budget and is excluded from latency. Compare the [service level notes](../../observability/slo.md).

---

Previous · [PromQL and recording rules](prometheus-recording-rules.md) · Next · [Error budgets and remaining allowance](error-budgets.md)
