# Service level objectives

An alert on "5% errors" says that something is wrong, not whether it matters. An objective says first how good is good
enough, for the one thing customers care about most here: sending money (`POST /api/v1/transfers`).

| Name | Objective over 30 days | Error budget |
|---|---|---|
| `transfer-availability` | 99.9% of the requests are answered without a server error (5xx) | 1 of 1,000 |
| `transfer-latency` | 99% of those take at most 500 ms | 1 of 100 |

"Not enough money" (4xx) is a correct answer and costs no budget.

## Burn rate

The burn rate says how fast the budget is used. At 1 it lasts exactly 30 days. The alerts
(`infra/prometheus/slo/slo.rules.yml`) look at two windows at once:

| Alert | Burn rate | Long window | Short window | Budget used until then |
|---|---|---|---|---|
| `ErrorBudgetBurnFast` (critical) | 14.4 | 1 h | 5 min | 2% |
| `ErrorBudgetBurnFast` (critical) | 6 | 6 h | 30 min | 5% |
| `ErrorBudgetBurnSlow` (warning) | 3 | 1 day | 2 h | 10% |
| `ErrorBudgetBurnSlow` (warning) | 1 | 3 days | 6 h | 10% |

The long window makes sure that it matters, the short one that it still happens. So a short outage does not wake anybody
hours later. At least five bad requests are needed: at night, one failure out of two requests would look like 50%.

Look at it in Grafana, dashboard **Digital Wallet — Service levels**, or in Prometheus:

```
slo:error_ratio:rate1h                 share of bad requests in the last hour
slo:error_budget_remaining:ratio30d    1 = untouched, 0 = used up, below 0 = objective missed
```

When the budget is used up, the agreement is usually: repair first, new features later. When much of it is left, more
risk is fine.

## What it cannot see

- Requests that never arrive, because all instances are down. `WalletBackendDown` covers that.
- The first failure of a new instance: `rate()` needs a value before it.
- Emails that arrive late. That would be an objective of its own.
