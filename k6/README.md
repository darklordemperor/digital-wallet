# k6 Load & Concurrency Benchmark

This suite stress-tests the Digital Wallet money engine under concurrent load:

1. **Opposite-direction transfers (`alice` ↔ `bob`)** — verifies `SELECT ... FROM wallets WHERE id IN (:id1, :id2) ORDER BY id ASC FOR NO KEY UPDATE` prevents PostgreSQL deadlocks.
2. **Idempotency replay** — sends duplicate `Idempotency-Key` requests and verifies identical `transferId` responses with zero double-debits.
3. **Post-load ledger reconciliation** — calls `POST /api/v1/admin/reconciliation` in `teardown()` and fails the run if `mismatchCount > 0` or any transfer / reversal double-entry pair is unbalanced.

Demo password defaults to the seeder's `DemoPass123!` (override with `-e DEMO_PASSWORD=...`). Latest numbers: [RESULTS.md](./RESULTS.md).

## Prerequisites

- Backend running with `dev` profile (so `alice@wallet.demo`, `bob@wallet.demo`, and `admin@wallet.demo` exist) without rate limits, daily limit or emailed codes. The run moves more than the default 50,000 THB a day, and waiting for an emailed code (about a second) would leave the money path almost idle:
  ```powershell
  # Windows PowerShell
  $env:RATE_LIMIT_ENABLED="false"
  $env:TRANSFER_DAILY_LIMIT="100000000.00"
  $env:TRANSFER_OTP_REQUIRED="false"
  .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
  ```
- [k6](https://k6.io/docs/get-started/installation/) installed locally, or run via Docker (`grafana/k6`).

## Run Locally

```bash
k6 run k6/wallet-load-test.js
```

To include the emailed codes, leave `TRANSFER_OTP_REQUIRED` on and use an address that also reaches the notification service: the frontend, not the backend.

```bash
k6 run -e BASE_URL=http://localhost:8088 k6/wallet-load-test.js
```

## Run via Docker (no local k6 required)

```powershell
docker run --rm -i --add-host=host.docker.internal:host-gateway `
  -e BASE_URL=http://host.docker.internal:8080 `
  grafana/k6 run - < k6/wallet-load-test.js
```
