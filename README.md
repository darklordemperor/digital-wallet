# Digital Wallet (Full Stack Monorepo)

Portfolio full-stack project with simulated THB money, built to demonstrate **money correctness under concurrency**, Clean Architecture with ArchUnit enforcement, hand-written SQL via Spring `JdbcClient`, PostgreSQL 18, Transactional Outbox + Apache Kafka (KRaft), and an Angular 22 Signals UI styled with Tailwind CSS v4.

---

## Tech Stack
- **Backend (`backend/`)**: Java 21, Maven Wrapper (`mvnw`), Spring Boot `4.2.0`, Spring `JdbcClient` (no JPA), PostgreSQL 18 (`uuidv7()`, `TIMESTAMPTZ`, `NUMERIC(19,2)`, `JSONB`), Flyway (`V1`–`V14` migrations), Spring Security (stateless JWT + rotated SHA-256 hashed refresh tokens with reuse detection, `USER`/`ADMIN` role isolation, in-memory or Redis rate limiting), Jakarta Validation, Spring for Apache Kafka, Micrometer + Prometheus, springdoc-openapi Swagger UI (`dev` profile only).
- **Frontend (`frontend/`)**: Angular `22.3` (standalone components + Signals), Tailwind CSS v4 (Light Fintech Sapphire -> Ocean Teal theme), responsive layout (desktop sidebar + mobile bottom navigation), `proxy.conf.json`, Vitest, Playwright E2E, `angular-eslint`, Prettier.
- **Infrastructure & Quality**: Docker Compose (`postgres:18-alpine` + `apache/kafka:3.9.0` KRaft mode, optional `app` profile with backend + nginx frontend images), Testcontainers, ArchUnit, Spotless (`palantirJavaFormat`), Checkstyle, JaCoCo, GitHub Actions CI (path-filtered `backend/`, `frontend/`, SonarQube Cloud), Dependabot.

---

## Repository Layout
```text
digital-wallet/
├── backend/src/main/java/com/example/wallet/
│   ├── domain/          # model, exception (plain Java, no Spring)
│   ├── application/     # usecase, port/out
│   ├── adapter/         # in/web, in/kafka, in/scheduling, out/persistence, out/messaging, out/metrics
│   └── config/          # security, JWT, rate limiting, Kafka, OpenAPI, DevDataSeeder
├── frontend/src/app/
│   ├── core/            # auth (Signals), interceptor, guards, SSE stream, layout, API services
│   └── features/        # auth, dashboard, transfer (+ scheduled), history (+ CSV export), admin
├── frontend/e2e/        # Playwright full-stack E2E tests
├── .github/workflows/   # backend-ci.yml, frontend-ci.yml, sonar.yml
├── docker-compose.yml
├── AGENTS.md / CLAUDE.md / GEMINI.md
└── PROGRESS.md
```

---

## Concurrency & Money Correctness Guarantees
1. **Clean Architecture**: `adapter -> application -> domain`, enforced automatically by `ArchitectureTest` (ArchUnit).
2. **Deadlock-Free Wallet Locking**: Every transfer locks both wallets inside a single DB transaction using PostgreSQL ascending UUID order (`WHERE id IN (:firstId, :secondId) ORDER BY id ASC FOR UPDATE`).
3. **Strict Idempotency**: `POST /api/v1/topups` and `POST /api/v1/transfers` require an `Idempotency-Key` header. Replaying the same key with the same normalized payload returns the original response; reusing the key with a different payload returns `409 Conflict` (`ProblemDetail`).
4. **Transactional Outbox (No Dual Writes)**: Transfers never call `KafkaTemplate.send()` directly. They insert into `outbox_events` inside the same DB transaction; `OutboxEventPublisher` polls with `FOR UPDATE SKIP LOCKED` and marks `published_at` only after broker acknowledgement.
5. **At-Least-Once Consumer Deduplication & DLT**: Kafka consumers deduplicate by `(consumer_group, event_id)` in `processed_events`. Poison messages retry via `FixedBackOff` and route to `wallet.transfer.completed.DLT`.
6. **Scheduled Transfers Run Exactly Once per Occurrence**: each due schedule is locked with `FOR UPDATE SKIP LOCKED` and executed through the normal transfer path with the idempotency key `sched-<id>-<occurrence epoch>`, in the same transaction that advances `next_run_at`. Parallel workers or a retry after a crash cannot debit twice.
7. **Freeze Serializes with Money Movement**: admin freeze/unfreeze locks the wallet row, so it cannot interleave with an in-flight top-up or transfer.
8. **Refresh Token Reuse Detection**: presenting an already-rotated refresh token revokes every session of that user.
9. **Daily Limit Under the Wallet Lock**: the sum of today's outgoing transfers is checked while the sender wallet is locked, so concurrent transfers cannot both pass against the same remaining budget. Reversed transfers stop counting.
10. **Reversals Never Rewrite History**: an admin reversal adds `REVERSAL_OUT` / `REVERSAL_IN` ledger rows (same ascending lock order as transfers), is unique per transfer, and is idempotent per key. `LedgerReconciliationJob` checks every 15 minutes that each wallet balance equals the net of its ledger.
11. **Paying by Alias Hides Emails**: transfers to a bank account or PromptPay phone (mock aliases a user links to their wallet) show the sender a masked name and number; history and notifications never reveal the other side's email.
12. **2FA Codes Are Single-Use**: TOTP secrets are stored AES-GCM encrypted; each time step and each recovery code is accepted once. The step-up code for large transfers is checked inside the transfer transaction, after the idempotency replay check.

---

## REST & SSE API Summary

All errors return RFC 9457 `ProblemDetail` (`application/problem+json`) with `code` and `requestId`.

| Method & Path | Auth | Notes |
|---|---|---|
| `POST /api/v1/auth/register` | Public | `201`, `409` — creates user + `THB` wallet + audit log |
| `POST /api/v1/auth/login` | Public | `200`, `401`, `423` — JWT + refresh token, or `{ mfaRequired, challengeToken }` when 2FA is on; 5 wrong passwords lock the account 15 min |
| `POST /api/v1/auth/login/mfa` | Public | `200`, `401`, `423` — second step: `{ challengeToken, code }` (TOTP or recovery code; 5 tries, 5 min) |
| `POST /api/v1/auth/refresh` | Public | `200`, `401` — rotates refresh token with `FOR UPDATE` lock; reuse revokes all sessions |
| `POST /api/v1/auth/logout` | Public | `204` — revokes the given refresh token (idempotent) |
| `GET /api/v1/wallets/me` | Bearer | `200`, `401` — authenticated user's wallet balance & status |
| `GET /api/v1/wallets/me/daily-limit` | Bearer | `200` — limit, used and remaining today (`Asia/Bangkok` day) |
| `POST /api/v1/me/password` | Bearer | `204`, `422` — change password; revokes every refresh token |
| `GET/POST /api/v1/me/aliases` · `DELETE /{id}` | Bearer | `201`, `409`, `422` — link a PromptPay phone or bank account to my wallet (mock, max 5) |
| `GET /api/v1/me/2fa` · `POST /2fa/setup` · `/2fa/enable` · `/2fa/disable` | Bearer | TOTP set-up (QR `otpauth://` URI), 10 recovery codes, turn off with password + code |
| `GET /api/v1/banks` | Bearer | `200` — supported Thai banks with account-number lengths |
| `POST /api/v1/recipients/lookup` | Bearer | `200`, `404`, `422` — masked name of the owner of a phone / account |
| `GET/POST /api/v1/recipients/saved` · `DELETE /{id}` | Bearer | saved recipients (max 50; saving again renames) |
| `POST /api/v1/topups` | Bearer + `Idempotency-Key` | `201`, `400`, `409`, `422` — simulated THB top-up |
| `POST /api/v1/transfers` | Bearer + `Idempotency-Key` | `201`, `403`, `404`, `409`, `422` — `recipient: { type: BANK_ACCOUNT\|PROMPTPAY_PHONE, bankCode, value }` (or legacy `recipientEmail`); daily limit `422 DAILY_LIMIT_EXCEEDED`; with 2FA on, amounts >= 10,000 need `otp` (`403 MFA_REQUIRED`) |
| `GET /api/v1/transactions` | Bearer | `200` — `?from=&to=&type=&page=0&size=20` |
| `GET /api/v1/transactions/export.csv` | Bearer | `200 text/csv` — same filters, all pages (max 50,000 rows), Excel-safe |
| `GET /api/v1/transactions/statement.pdf` | Bearer | `200 application/pdf` — monthly statement PDF (`?month=YYYY-MM`, pure-Java PDF 1.4) |
| `GET/DELETE /api/v1/cards` · `POST /api/v1/topups/card/intents` · `/3ds/verify` | Bearer (`USER`) | 3DS credit card top-up with saved cards + mock email OTP + HMAC webhook settlement |
| `POST /api/v1/webhooks/payment-gateway` | HMAC-SHA256 | signed payment gateway callback (`X-Webhook-Timestamp`, `X-Webhook-Signature`) |
| `POST /api/v1/scheduled-transfers` | Bearer | `201`, `400`, `404`, `422` — `ONCE`/`DAILY`/`WEEKLY`/`MONTHLY` from `startAt` |
| `GET /api/v1/scheduled-transfers` | Bearer | `200` — my schedules |
| `POST /api/v1/scheduled-transfers/{id}/pause` · `/resume` · `DELETE /{id}` | Bearer | `200`, `404`, `422` — idempotent state changes |
| `GET /api/v1/admin/wallets` | `ADMIN` | `200`, `403` — `?email=&status=&page=&size=` |
| `PATCH /api/v1/admin/wallets/{id}/status` | `ADMIN` | `200`, `400`, `403`, `404` — `{ "status": "FROZEN", "reason": "..." }` |
| `GET /api/v1/admin/audit-logs` | `ADMIN` | `200`, `403` — `?action=&entityId=&from=&to=&page=&size=` |
| `PUT /api/v1/admin/wallets/{id}/daily-limit` | `ADMIN` | `200` — `{ "dailyLimit": 20000.00 \| null, "reason": "..." }` |
| `POST /api/v1/admin/transfers/{id}/reversal` | `ADMIN` + `Idempotency-Key` | `201`, `409`, `422` — compensating ledger entries; once per transfer |
| `POST /api/v1/admin/reconciliation` | `ADMIN` | `200` — wallet balances vs ledger report |
| `GET /api/v1/admin/transactions` | `ADMIN` | `200` — platform-wide customer transaction monitor (`?email=&type=&page=&size=`) |
| `GET /api/v1/admin/webhooks` · `POST /{id}/retry` | `ADMIN` | `200` — inspect payment webhook deliveries & idempotently replay |
| `GET /api/v1/admin/risk-alerts` · `POST /{id}/dismiss` · `/{id}/freeze` | `ADMIN` | `200` — review fraud/velocity alerts and dismiss or freeze flagged wallet |
| `GET /api/v1/summaries/daily` | Bearer | `200` — `?days=7` daily transfer In/Out totals (Kafka-backed) |
| `GET /api/v1/notifications/stream` | Bearer | `text/event-stream` — live `transfer-received` SSE notifications |
| `GET /api/v1/notifications` · `/unread-count` · `POST /{id}/read` · `/read-all` | Bearer | persistent inbox (money received, reversals) |

Rate limits (per minute): login/register/2FA login 10 per IP, refresh/logout 30 per IP, transfers, top-ups and recipient lookups 30 per user, password/2FA changes 10 per user. Buckets live in memory or, with `RATE_LIMIT_STORE=redis`, in Redis (shared by all instances; fails open if Redis is down). Over the limit: `429 RATE_LIMITED` with `Retry-After`.

Swagger UI (`dev` profile only): `http://localhost:8080/swagger-ui.html`

Prometheus metrics: `GET /actuator/prometheus` (unauthenticated — keep the backend port private). Custom meters: `wallet_transfers_completed_total`, `wallet_topups_completed_total`, `wallet_outbox_pending`, `wallet_outbox_oldest_pending_age_seconds`, `wallet_kafka_dlt_records_total`, `wallet_ratelimit_rejected_total`, `wallet_ratelimit_store_errors_total`, `wallet_reconciliation_mismatch_count`, `wallet_reconciliation_last_run_seconds`.

---

## Quick Start (Local Development)

### 1. Start PostgreSQL 18 & Kafka (KRaft)
```bash
docker compose up -d --wait
```
- PostgreSQL 18: `localhost:5439` (DB `wallet`, user `wallet`, password `wallet`)
- Apache Kafka: `localhost:9092`

### 2. Run Backend (`dev` profile with auto-seeded mock data)
```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```
*(On Windows PowerShell, use `.\mvnw.cmd`)*

### 3. Run Frontend
```bash
cd frontend
npm install
npm start
```
Open `http://localhost:4200` (proxies `/api/**` to `http://localhost:8080`).

### Alternative: whole stack in containers + Observability (Prometheus & Grafana)
```bash
cp .env.example .env   # then set JWT_SECRET, TOTP_ENCRYPTION_KEY, and PAYMENT_WEBHOOK_SECRET
docker compose --profile app up -d --build
docker compose --profile observability up -d   # Prometheus :9091, Grafana :3006 (admin/admin)
```
Open `http://localhost:8088` (served via hardened Nginx with CSP/security headers). Runs without the `dev` profile, so no demo data is seeded. The containerized backend uses Redis (`:6379`) for rate limits.

### Load & Concurrency Benchmark (k6)
See [k6/README.md](./k6/README.md) to run opposite-direction concurrent transfers, idempotency replays, and automatic post-load ledger reconciliation (`mismatchCount == 0`).

### Configuration
| Env var | Default | Notes |
|---|---|---|
| `JWT_SECRET` | none (required) | >= 32 bytes; the `dev` profile supplies a dev-only value |
| `TOTP_ENCRYPTION_KEY` | none (required) | base64 of 32 bytes; encrypts stored 2FA secrets. Keep it stable |
| `PAYMENT_WEBHOOK_SECRET` | none (required) | >= 32 bytes; HMAC-SHA256 secret for payment gateway webhooks (`dev` supplies a dev-only value) |
| `RATE_LIMIT_ENABLED` | `true` | |
| `RATE_LIMIT_STORE` | `memory` | `redis` for several instances (`REDIS_HOST`, `REDIS_PORT`, `REDIS_HEALTH_ENABLED`) |
| `TRANSFER_DAILY_LIMIT` | `50000.00` | per wallet per `Asia/Bangkok` day; admins can override per wallet |
| `MFA_STEP_UP_AMOUNT` | `10000.00` | transfers at or above need a 2FA code (users with 2FA on) |
| `LOGIN_MAX_FAILED_ATTEMPTS` / `LOGIN_LOCK_DURATION` | `5` / `PT15M` | account lockout |
| `RECONCILIATION_ENABLED` | `true` | ledger vs balance check every 15 min |
| `SCHEDULED_TRANSFERS_ENABLED` | `true` | poller every 30 s |
| `OUTBOX_RETENTION_DAYS` | `7` | published outbox rows older than this are deleted nightly |

---

## Dev Mock Data (Auto-Seeded in `dev` Profile)
On first boot with `dev` profile (`wallet.seed.enabled=true`), `DevDataSeeder` seeds deterministic, idempotent mock data: **20 users, 100 top-ups, 450 transfers across 30 days (1,000 ledger entries), 550 audit logs, and 353 daily summary rows**.

- Primary demo accounts (password: **`DemoPass123!`**):
  - `alice@wallet.demo` (~199 ledger rows / 20 pages)
  - `bob@wallet.demo` (~214 ledger rows / 22 pages)
  - `charlie@wallet.demo`
  - `admin@wallet.demo` (role `ADMIN`)
- To wipe the Docker volume and re-seed fresh:
  ```bash
  docker compose down -v
  docker compose up -d --wait
  ```

---

## Verification & Testing

### Backend (Spotless, Checkstyle, ArchUnit, Testcontainers PG18 + Kafka, JaCoCo)
```bash
cd backend
./mvnw spotless:check checkstyle:check verify
```
On Windows, if Kafka-backed tests fail with `Unable to establish loopback connection`, set `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'` (create the folder first).

### Frontend (ESLint, Prettier, Vitest, Production Build, Playwright E2E)
```bash
cd frontend
npm run lint
npm run format:check
npm test -- --watch=false
npm run build
npm run e2e   # requires Docker + Backend (:8080) + Frontend (:4200) running
```

---

## Multi-Agent & Progress Tracking
- Canonical agent rules: [AGENTS.md](./AGENTS.md) ([CLAUDE.md](./CLAUDE.md), [GEMINI.md](./GEMINI.md))
- Detailed build progress & commit log: [PROGRESS.md](./PROGRESS.md)
