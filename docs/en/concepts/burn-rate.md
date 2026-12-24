# Multi-window burn rate alerts

**English** · [ภาษาไทย](../../th/concepts/burn-rate.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Service levels and alerts

## Why can a short burst of failures stop paging before the hourly chart recovers?

Burn rate compares the observed bad fraction to the allowed fraction. At 1 the service is spending its allowance at the target pace. At 14.4 times that pace, one hour consumes about 2% of a 30-day allowance under steady traffic.

```mermaid
flowchart TD
    N0["Long window exceeds threshold"] --> N1["All conditions hold"]
    N2["Short window still elevated"] --> N1
    N3["Enough estimated bad requests"] --> N1 --> N4["Critical alert"]
    N5["Short window recovers"] --> N6["Pair no longer fires"]
```

## How the wallet implements it

[slo.rules.yml · L145–158](../../../infra/prometheus/slo/slo.rules.yml#L145-L158)

```yaml
- alert: ErrorBudgetBurnFast
  expr: |
    (
      slo:error_ratio:rate1h > on (slo) 14.4 * slo:error_budget:ratio
      and on (slo) slo:error_ratio:rate5m > on (slo) 14.4 * slo:error_budget:ratio
      and on (slo) slo:bad_requests:rate1h * 3600 >= 5
    )
    or
    (
      slo:error_ratio:rate6h > on (slo) 6 * slo:error_budget:ratio
      and on (slo) slo:error_ratio:rate30m > on (slo) 6 * slo:error_budget:ratio
      and on (slo) slo:bad_requests:rate6h * 21600 >= 5
    )
  labels: {severity: critical}
```

The fast rule checks one hour and five minutes together at 14.4 times the allowance. Its second path checks six hours and 30 minutes at six times the allowance. Either pair can trigger it. Each path requires at least five estimated bad requests in its long window.

[slo.test.yml · L20–32](../../../infra/prometheus/slo/slo.test.yml#L20-L32)

```yaml
alert_rule_test:
  - eval_time: 62m
    alertname: ErrorBudgetBurnFast
    exp_alerts: []
  - eval_time: 80m
    alertname: ErrorBudgetBurnFast
    exp_alerts:
      - exp_labels: {severity: critical, slo: transfer-availability}
        exp_annotations: {summary: "transfer-availability: 1.667% bad requests; the error budget will be gone in days"}
  # The hour still looks bad, but nothing fails any more.
  - eval_time: 115m
    alertname: ErrorBudgetBurnFast
    exp_alerts: []
```

The rule test simulates a burst of 5xx responses. It expects no alert at minute 62, a critical availability alert at minute 80 and none at minute 115. The longer window still includes failures after the incident ends, but the shorter window has recovered.

## What to check

Compare [the warning thresholds](../../../infra/prometheus/slo/slo.rules.yml#L161-L173) with the critical rule. When triaging, check which objective and window pair fired before inferring that the outage is still active.

---

Previous · [Error budgets and remaining allowance](error-budgets.md) · Next · [Alert inhibition and notification routing](alert-inhibition.md)
