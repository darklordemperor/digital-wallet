# k6 Results

## 2026-12-23 — events published right after the commit, service with its own database

**Setup**: as below, one notification service instance. "Before" is `6b21c51` (polls the outbox once a second, 50 events at most),
"after" is `1149d90`. The PC also ran other programs; the same build gave 164 and 80 iterations per second within minutes, so
only large differences mean something.

**With emailed codes** (the default)

| | 2026-12-22 | After |
|---|---|---|
| Iterations per second | 7.9 / 8.0 / 8.2 | 32 / 31 / 32 |
| Transfer p95 | 35 / 30 / 18 ms | 26 / 117 / 92 ms |

Codes come about four times as fast. One of 1,280 checks failed in the first run (one transfer), none in the others.

**The money path at full load** (`TRANSFER_OTP_REQUIRED=false`), run one after the other on the same morning

| | Before | After | After, only polling |
|---|---|---|---|
| Iterations per second | 150 / 114 / 107 | 119 / 90 / 77 | 90 / 93 / 85 |
| Transfer p95 | 114 / 144 / 151 ms | 155 / 161 / 193 ms | 189 / 187 / 209 ms |
| Events not sent at the end | 9,175 | 0 | 0 |

At full load "after" is about a quarter slower. "Before" could send only 50 events a second, so two thirds of them were still
waiting at the end; now they are sent and handled while the transfers run, on the same CPU. Every version slows down from run to
run: the daily limit adds up all transfers the two test wallets made that day.

**A deadlock**: one series had one, in the first run. The day's first summary row of a wallet locks the wallet (foreign key), in
the order sender, recipient; transfers lock in the order of ids. The consumer now uses that order too
(`DailySummaryLockOrderIntegrationTest` fails without the fix). The numbers above are from before this fix.

## 2026-12-22 — before and after the modular monolith and the notification service

**Setup**: Docker Compose stack with an empty database for each series, `dev` profile, k6 in the same Docker network, through
nginx. `RATE_LIMIT_ENABLED=false` and `TRANSFER_DAILY_LIMIT=100000000.00`: with the default limit, long runs stop at
50,000 THB a day. "Before" is `a6ee0ec`, "after" is `dc22097`. Three runs each, same k6 script.

**The money path at full load** (`TRANSFER_OTP_REQUIRED=false`)

| | Before | After |
|---|---|---|
| Transfer p95, runs 1 / 2 / 3 | 96 / 93 / 104 ms | 97 / 99 / 97 ms |
| Transfer average | 43 / 47 / 51 ms | 45 / 49 / 53 ms |
| Iterations per second | 170 / 160 / 148 | 163 / 154 / 141 |
| Failed requests, deadlocks, ledger mismatches | 0, 0, 0 | 0, 0, 0 |

No clear difference: "after" is about 4 % slower on average, while runs of the same version differ by 13–14 %. Each series
slows down from run to run.

**With emailed codes** (the default)

| | Before | After |
|---|---|---|
| Iterations per second | 132 / 127 / 129 | 7.9 / 8.0 / 8.2 |
| Transfer p95 | 116 / 115 / 108 ms | 35 / 30 / 18 ms |
| Failed requests, deadlocks, ledger mismatches | 0, 0, 0 | 0, 0, 0 |

This is the price of the separate service. The code used to be there in the response's own transaction; now it goes through
the outbox (read once a second) and Kafka, so each virtual user waits about a second for it. The lower p95 only means that the
server had less to do.

**Outage**: with the notification service stopped, a top-up and a code request still succeeded (201, 200) and the mailbox
returned 502. The email arrived after the service started again.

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
