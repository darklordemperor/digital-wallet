# Error budgets and remaining allowance

**English** · [ภาษาไทย](../../th/concepts/error-budgets.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Service levels and alerts

## How much room is left for failures this month?

An error budget is the share of requests that may miss an objective. The wallet uses a rolling 30-day window. With 10,000 transfer requests and a 99.9% availability target, the allowance is ten server errors. Four errors consume 40% of that allowance.

```mermaid
flowchart TD
    N0["Measured bad fraction"] --> N1["Divide by allowed fraction"] --> N2["Budget used"] --> N3["Subtract from one"] --> N4["Remaining fraction"]
```

## How the wallet implements it

[slo.rules.yml · L183–188](../../../infra/prometheus/slo/slo.rules.yml#L183-L188)

```yaml
- record: slo:error_budget_remaining:ratio30d
  labels: {slo: transfer-availability}
  expr: |
    1 - (sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status=~"5.."}[30d])) or 0 * sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[30d])))
      / sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST"}[30d]))
      / 0.001
```

The availability rule estimates the 30-day fraction of transfer requests with 5xx responses. It divides by 0.001 and subtracts the result from one. A remaining ratio of 0.6 means 60% of the allowance remains, even though 99.96% of responses avoided a server error.

[slo.rules.yml · L189–194](../../../infra/prometheus/slo/slo.rules.yml#L189-L194)

```yaml
- record: slo:error_budget_remaining:ratio30d
  labels: {slo: transfer-latency}
  expr: |
    1 - (sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[30d])) - sum(rate(http_server_requests_seconds_bucket{uri="/api/v1/transfers",method="POST",status!~"5..",le="0.5"}[30d])))
      / sum(rate(http_server_requests_seconds_count{uri="/api/v1/transfers",method="POST",status!~"5.."}[30d]))
      / 0.01
```

The latency calculation uses a different denominator and a 0.01 allowance. It counts slow non-5xx responses separately. Both rules can go below zero when an objective is missed. Old events leave the window as time advances.

## What to check

Check both series on [the service levels dashboard](../../../infra/grafana/dashboards/digital-wallet-slo.json). Confirm how much history is available. Configuring a 30-day query cannot recover samples from before monitoring began.

---

Previous · [Transfer service level objectives](transfer-slos.md) · Next · [Multi-window burn rate alerts](burn-rate.md)
