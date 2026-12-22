# k6 Results

## 2026-12-19 — local dev stack (Step 12)

**Setup**: backend jar with the `dev` profile and `RATE_LIMIT_ENABLED=false` on the host (`:8080`), Docker Postgres 18 + Kafka,
k6 run with `grafana/k6` in Docker (`BASE_URL=http://host.docker.internal:8080`). Scenarios as in `wallet-load-test.js`:
10 VUs opposite-direction `alice` ↔ `bob` transfers (ramping, 35 s) + 2 VUs idempotency replay (20 s), each transfer through
the email-OTP flow (`/transfers/otp` → mailbox → `/transfers`).

| Threshold / check | Result |
|---|---|
| `wallet_deadlock_errors count==0` | ✓ 0 |
| `wallet_transfer_duration_ms p(95)<750` | ✓ p95 = 122 ms (avg 93 ms, median 42 ms) |
| `http_req_failed rate<0.01` | ✓ 0.09 % (9 of 9,167) |
| Replay returned same status / same `transferId` | ✓ 245 / 245 |
| Post-load reconciliation: zero wallet mismatches | ✓ |
| Post-load double-entry: `TRANSFER_PAIRS` and `REVERSAL_PAIRS` = 0 violations | ✓ |
| Transfers succeeded (200/201) | 2,721 of 2,727 (99.8 %) |

Totals: 2,972 iterations, 9,167 HTTP requests, 3,220 checks (99.81 % passed), HTTP p95 104.6 ms.

**The 6 failed transfers / 9 failed requests** were all `dial: i/o timeout` from the k6 container to `host.docker.internal`
in the first seconds of the ramp (Docker Desktop host networking), not responses from the backend: no 5xx, no
deadlock, and the ledger stayed balanced. Running k6 natively on the host avoids this hop.

Reproduce:

```powershell
# backend with dev profile and rate limits off (or the "backend-dev-loadtest" launch config)
Get-Content k6\wallet-load-test.js -Raw | docker run --rm -i --add-host=host.docker.internal:host-gateway `
  -e BASE_URL=http://host.docker.internal:8080 grafana/k6 run -
```
