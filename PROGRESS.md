# Digital Wallet — Project Progress

Last updated: 2026-12-19
Repository root: `C:\projects\digital-wallet`

## Completed Build Order

### Step 1: Skeleton, Docker Compose, Flyway, Lint, Tests, GitHub Actions — DONE
- **Infra & CI**:
  - `docker-compose.yml`: PostgreSQL 18 (`postgres:18-alpine`) + Apache Kafka (`apache/kafka:3.9.0`, KRaft mode, no ZooKeeper) with healthchecks.
  - `.github/workflows/backend-ci.yml` & `.github/workflows/frontend-ci.yml` with path filters (`backend/**`, `frontend/**`).
  - `.github/dependabot.yml`, `sonar-project.properties`, `.gitignore`, `README.md`.
- **Backend (`backend/`)**:
  - Spring Boot `4.2.0`, Java `21`, Maven Wrapper (`mvnw` / `mvnw.cmd`).
  - Starters: `webmvc`, `jdbc` (`JdbcClient`, no JPA), `flyway` + `flyway-database-postgresql`, `security`, `validation`, `kafka`, `actuator`, `testcontainers` (`postgres:18-alpine`, `apache/kafka-native:latest`).
  - Additional libs: `springdoc-openapi-starter-webmvc-ui:3.3.0` (dev profile only, Bearer JWT scheme), `jjwt:0.13.0`, `archunit-junit5:1.5.1`.
  - Quality plugins: Spotless `3.12.0` (`palantirJavaFormat`), Checkstyle `3.6.0` (`config/checkstyle/checkstyle.xml`), JaCoCo `0.8.16`.
  - Flyway migration `src/main/resources/db/migration/V1__init.sql` with all 8 Phase 1 tables (`users`, `wallets` default `THB`, `refresh_tokens`, `topups`, `transfers`, `ledger_entries`, `audit_logs`, `outbox_events`) using PostgreSQL 18 native `uuidv7()`, `TIMESTAMPTZ`, `NUMERIC(19,2)`, and named constraints/indexes.
  - Structured ECS JSON logging (`application.yml`), `RequestIdFilter` (`X-Request-Id` -> MDC `requestId`), `GlobalExceptionHandler` (RFC 9457 `ProblemDetail`).
  - Tests: `ArchitectureTest` (3 ArchUnit rules), `FlywaySchemaMigrationTest`, `DigitalWalletBackendApplicationTests`.
- **Frontend (`frontend/`)**:
  - Angular `22.3` + Signals, Vitest `5.1`, `@playwright/test:1.66`, `angular-eslint:22.8`, Prettier `3.8`.
  - `proxy.conf.json` wired in `angular.json` (`serve.options.proxyConfig`).
  - Folder layout: `src/app/core/` and `src/app/features/{auth,dashboard,transfer,history}/`.
  - `playwright.config.ts` and `e2e/smoke.spec.ts`.

### Step 2: Auth & Auto-create Wallet — DONE
- **Endpoints implemented**:
  - `POST /api/v1/auth/register` (`201`, `400`, `409 EMAIL_ALREADY_EXISTS`) — normalizes email, creates `users` + `wallets` (`0.00 THB`, `ACTIVE`), stores SHA-256 hashed opaque refresh token, writes `USER_REGISTERED` to `audit_logs` in the same transaction.
  - `POST /api/v1/auth/login` (`200`, `400`, `401 INVALID_CREDENTIALS`).
  - `POST /api/v1/auth/refresh` (`200`, `400`, `401 INVALID_REFRESH_TOKEN`) — locks token row with `SELECT ... FOR UPDATE`, revokes old token, issues new access + refresh pair.
  - `GET /api/v1/wallets/me` (`200`, `401 UNAUTHORIZED` `ProblemDetail`).
- **Key classes**:
  - Domain: `User`, `Wallet`, `RefreshToken`, `AuditLog`, `AuthenticatedUser`, `DomainException`, `EmailAlreadyExistsException`, `InvalidCredentialsException`, `InvalidRefreshTokenException`, `ResourceNotFoundException`.
  - Application: `RegisterUseCase`, `LoginUseCase`, `RefreshTokenUseCase`, `GetMyWalletUseCase`, plus output ports (`UserRepository`, `WalletRepository`, `RefreshTokenRepository`, `AuditLogRepository`, `PasswordHasher`, `TokenService`).
  - Adapters/Config: `JdbcUserRepository`, `JdbcWalletRepository`, `JdbcRefreshTokenRepository`, `JdbcAuditLogRepository`, `JwtTokenService`, `JwtAuthenticationFilter`, `BcryptPasswordHasher`, `SecurityConfig`, `AuthController`, `WalletController`.
- **Tests**: `AuthAndWalletIntegrationTest` (4 integration tests on Testcontainers PostgreSQL 18).

### Step 3: Top up & Ledger — DONE
- **Endpoint implemented**:
  - `POST /api/v1/topups` (`201`, `400`, `401`, `409 IDEMPOTENCY_KEY_CONFLICT`, `422 WALLET_FROZEN`) — requires `Idempotency-Key` header.
- **Behavior**:
  - Locks wallet with `SELECT ... FOR UPDATE`.
  - Checks `(wallet_id, idempotency_key)` + SHA-256 `request_hash` of normalized scale-2 amount (`1000` == `1000.00`); replays original response on match, returns `409` on payload mismatch.
  - Updates `wallets.balance`, inserts `topups`, `ledger_entries` (`TOPUP`/`CREDIT`), and `audit_logs` (`TOPUP_COMPLETED`) in one DB transaction.
- **Key classes**:
  - Domain: `Topup`, `LedgerEntry`, `IdempotencyKeyConflictException`, `WalletFrozenException`.
  - Application: `TopupUseCase`, `TopupResult`, `RequestHashUtil`, `TopupRepository`, `LedgerEntryRepository`.
  - Adapters: `JdbcTopupRepository`, `JdbcLedgerEntryRepository`, `TopupController`.
- **Tests**: `TopupIntegrationTest` (3 tests including 8-thread concurrent top-up + duplicate `Idempotency-Key` deduplication on PostgreSQL 18).

### Step 4: Transfer + Concurrency & Duplicate-Request Tests — DONE
- **Endpoint implemented**:
  - `POST /api/v1/transfers` (`recipientEmail`, `amount`, optional `note`) with `Idempotency-Key` header (`201`, `400`, `401`, `404 RECIPIENT_NOT_FOUND`, `409 IDEMPOTENCY_KEY_CONFLICT`, `422 INSUFFICIENT_BALANCE` / `SELF_TRANSFER_NOT_ALLOWED` / `WALLET_FROZEN`).
- **Behavior (all in one DB transaction, zero `KafkaTemplate.send()`)**:
  - Takes sender strictly from JWT; rejects self-transfer.
  - Locks both wallets in PostgreSQL ascending `id` order (`WHERE id IN (:firstId, :secondId) ORDER BY id ASC FOR UPDATE`) to prevent deadlocks.
  - Checks `(from_wallet_id, idempotency_key)` + SHA-256 `request_hash` after locking; replays original result on match, throws `409` on payload mismatch.
  - Checks wallet `ACTIVE` status and sufficient balance, updates both wallets, inserts `transfers`, 2 `ledger_entries` (`TRANSFER_OUT`/`DEBIT` + `TRANSFER_IN`/`CREDIT`), `audit_logs` (`TRANSFER_COMPLETED`), and `outbox_events` (`wallet.transfer.completed`).
- **Key classes**:
  - Domain: `Transfer`, `OutboxEvent`, `InsufficientBalanceException`, `SelfTransferNotAllowedException`.
  - Application: `TransferUseCase`, `TransferResult`, `TransferRepository`, `OutboxEventRepository`, `WalletRepository.findByIdsInOrderForUpdate`.
  - Adapters: `JdbcTransferRepository`, `JdbcOutboxEventRepository`, `JdbcWalletRepository`, `TransferController`.
- **Tests**: `TransferIntegrationTest` (5 integration tests on PostgreSQL 18 Testcontainers):
  - Happy path + debit/credit ledger + audit log + outbox event + idempotency replay + `409` conflict.
  - Error cases: `404 RECIPIENT_NOT_FOUND`, `422 SELF_TRANSFER_NOT_ALLOWED`, `422 INSUFFICIENT_BALANCE`.
  - Concurrency (overdraft guard): 10 parallel threads x `100.00` on `500.00` balance -> 5 succeed, 5 fail with `InsufficientBalanceException`, exact `0.00` / `500.00`.
  - Concurrency (deadlock prevention): 10 parallel opposite-direction transfers (`A->B` and `B->A`) -> 0 deadlocks, all 10 succeed, exact `900.00` / `1100.00` (`2000.00` conserved).
  - Concurrency (duplicate retries): 5 parallel retries with same `Idempotency-Key` -> all return same `transferId`, debited once.

### Step 5: Transaction History & Angular Phase 1 Screens — DONE
- **Backend (`5A`)**:
  - `GET /api/v1/transactions?from=&to=&type=&page=0&size=20` (`200`, `400`, `401`) joining `ledger_entries` with counterparty user email and transfer `note`, ordered `created_at DESC, id DESC`, with total count & pagination metadata.
  - Key classes: `TransactionItem`, `PagedResult`, `GetTransactionHistoryUseCase`, `JdbcLedgerEntryRepository.findTransactions`, `TransactionController`, `TransactionHistoryIntegrationTest`.
- **Frontend (`5B` — Tailwind CSS v4 + Option A Light Fintech: Sapphire -> Ocean Teal)**:
  - Styling: `.postcssrc.json` (`@tailwindcss/postcss`), `src/styles.scss` with Sapphire -> Ocean Teal gradient design tokens (`--gradient-hero`, `--gradient-cta`, `font-money` tabular-nums) and `Inter` + `JetBrains Mono` in `src/index.html`.
  - `core/`: `wallet.models.ts`, `AuthService` (Angular Signals + localStorage), `authInterceptor` (Bearer JWT + automatic 401 refresh & retry), `authGuard` / `guestGuard`, `WalletApiService`, responsive `AppShellComponent` (desktop left sidebar + mobile bottom navigation bar).
  - `features/`:
    - `auth/`: `LoginComponent` & `RegisterComponent` (split-screen gradient hero on desktop, stacked card on mobile).
    - `dashboard/`: `DashboardComponent` (gradient balance hero card, quick top-up presets + form with `Idempotency-Key`, recent 5 transactions).
    - `transfer/`: `TransferComponent` (recipient email + amount + note, **Confirm step**, `Idempotency-Key` lifecycle: generate once, reuse on retry, renew on form change or after success) + `transfer.component.spec.ts`.
    - `history/`: `HistoryComponent` (type filter pills, date range inputs, desktop table / mobile stacked cards, pagination).

### Step 6: SonarQube Cloud & Playwright E2E — DONE
- **SonarQube Cloud**:
  - Updated `sonar-project.properties` with Java 21, UTF-8, JaCoCo XML coverage path, and test/artifact exclusions.
  - Added `.github/workflows/sonar.yml` using `SonarSource/sonarqube-scan-action@v5` (guarded by `vars.SONAR_PROJECT_KEY` & `vars.SONAR_ORGANIZATION` and `secrets.SONAR_TOKEN`).
- **Playwright E2E (`frontend/e2e/`)**:
  - Installed Playwright Chromium browser binary locally.
  - Updated `e2e/smoke.spec.ts` and added `e2e/wallet-phase1.spec.ts` covering:
    1. Full Phase 1 flow: Register -> Top up `1,000.00 THB` -> Transfer `250.50 THB` with Confirm step -> Balance `749.50 THB` -> History filter (`Top Up` / `Reset`).
    2. Mobile responsive check (`390x844`): bottom navigation visible, zero horizontal overflow.
- **Docker Compose PG 18 Fixes (verified live)**:
  - Updated `docker-compose.yml` Postgres 18 volume mount to `/var/lib/postgresql` (required by PostgreSQL 18+ Docker images) and host port to `5439:5432` (matching default `DB_URL` in `backend/src/main/resources/application.yml`) to avoid host port conflicts on Windows.

### Step 7: Phase 2 — Kafka — DONE
- **Database**:
  - `backend/src/main/resources/db/migration/V2__phase2_kafka.sql`: `processed_events` (`(consumer_group, event_id)` PK for consumer deduplication) and `daily_wallet_summaries` (`(wallet_id, summary_date)` PK with non-negative constraints).
- **Outbox Publisher & Kafka Config**:
  - `OutboxEventPublisher` (`@Scheduled` polling `outbox_events` with `FOR UPDATE SKIP LOCKED`, publishes to `wallet.transfer.completed` with `X-Event-Id` header, marks `published_at = NOW()` only after broker ack).
  - `KafkaConfig`: auto-creates `wallet.transfer.completed` and `wallet.transfer.completed.DLT` (3 partitions each), configures `DefaultErrorHandler` + `DeadLetterPublishingRecoverer` + `FixedBackOff(500L, 2L)`.
- **Consumers (Deduplicated via `processed_events`)**:
  - `TransferNotificationConsumer` (`wallet-notification-group`) -> pushes `transfer-received` to recipient via `SseNotificationHub`.
  - `DailySummaryConsumer` (`wallet-summary-group`) -> idempotently upserts `daily_wallet_summaries` (`total_out` for sender, `total_in` for recipient).
- **Endpoints**:
  - `GET /api/v1/notifications/stream` (`text/event-stream`, Bearer JWT).
  - `GET /api/v1/summaries/daily?days=7` (`200 OK`, 1–30 days zero-filled timeline).
- **Backend Tests**: `KafkaOutboxAndConsumersIntegrationTest` (2 tests on Testcontainers PostgreSQL 18 + Apache Kafka: Outbox -> Kafka -> DailySummary + deduplication replay, and malformed payload retry -> `wallet.transfer.completed.DLT`).
- **Frontend**:
  - `NotificationStreamService` (`fetch` + `ReadableStream` SSE with `Authorization: Bearer <token>` and auto-reconnect).
  - Live Emerald transfer-received toast in `AppShellComponent`.
  - Responsive 7-day In/Out transfer bar chart + auto-refresh on SSE notification in `DashboardComponent`.

- **Dev Mock Data Seeder (`DevDataSeeder`)**:
  - `@Profile("dev")` + `wallet.seed.enabled=true` (disabled in `application.yml` so tests/prod are unaffected), deterministic `Random(20261217L)`, idempotent (skips if `alice@wallet.demo` exists).
  - Seeds **20 users** (`alice`, `bob`, `charlie`, `admin` + `user01`–`user16` @ `wallet.demo`, password `DemoPass123!`), **100 top-ups**, **450 transfers** across 30 days = **1,000 `ledger_entries`**, **550 `audit_logs`**, and **353 `daily_wallet_summaries`** in ~2.06s.
  - Verified live in Docker PostgreSQL (`digital-wallet-postgres` on `:5439`) with `balance_mismatches = 0` across all wallets.

### Step 8: Hardening & Phase 3 (in progress, 2026-12-18)
- **8.1 Config hardening — DONE**:
  - `wallet.security.jwt-secret` has no default anymore (`${JWT_SECRET:}`); `JwtProperties` fails fast at startup when the secret is blank, shorter than 32 bytes, or TTLs are not positive. `application-dev.yml` supplies a dev-only secret; tests get one from `src/test/resources/config/application.yml`.
  - `OutboxCleanupJob` (`@Scheduled`, cron `wallet.outbox.cleanup-cron`, default `0 30 3 * * *`) deletes published `outbox_events` older than `wallet.outbox.retention-days` (default 7, env `OUTBOX_RETENTION_DAYS`) in batches of 1,000 with `FOR UPDATE SKIP LOCKED`; unpublished rows are never deleted.
  - Tests: `JwtPropertiesTest` (4), `OutboxCleanupJobIntegrationTest` (1).
- **8.2 Logout & refresh-token reuse detection — DONE**:
  - `POST /api/v1/auth/logout` (`{ "refreshToken": "..." }`, `204`, `400` if blank) via `LogoutUseCase`: revokes the token and writes `USER_LOGGED_OUT`; unknown/already-revoked tokens are silent no-ops.
  - `RefreshTokenUseCase`: presenting an already-revoked (rotated) token revokes **all** active refresh tokens of that user and writes `REFRESH_TOKEN_REUSE_DETECTED` (`@Transactional(noRollbackFor = InvalidRefreshTokenException.class)` so the revocation commits while returning `401`).
  - Frontend `AuthService`: `logout()` calls the API (best effort) before clearing the session; `refresh()` is single-flight (`shareReplay`) so parallel `401`s never reuse the same refresh token.
  - Tests: `LogoutAndTokenReuseIntegrationTest` (3), `auth.service.spec.ts` (5).
- **8.3 Unit tests — DONE**:
  - Backend (JUnit 5 + Mockito, no Spring context): `RequestHashUtilTest` (scale normalization, sub-satang rejection, SHA-256 vector), `RefreshTokenUseCaseTest` (rotate, reuse -> revoke all + audit, expired, unknown), `OutboxCleanupJobTest` (batch loop, retention validation).
  - Frontend (Vitest + TestBed): `auth.interceptor.spec.ts` (bearer header, skip auth endpoints, refresh + retry, single refresh for parallel 401s, logout on refresh failure), `auth.guard.spec.ts`, `wallet-api.service.spec.ts` (Idempotency-Key header, note trimming, query params), `history.component.spec.ts` (initial load, type filter, pagination, empty state).
  - Totals: backend 38 tests, frontend 24 tests.
- **8.4 Rate limiting — DONE** (no new dependency):
  - `TokenBucketRateLimiter` (in-memory, continuous refill, idle buckets evicted every minute) + `RateLimitFilter` added to the security chain **after** `JwtAuthenticationFilter` (not a `@Component`, so it is not also registered as a servlet filter).
  - Budgets per minute (`wallet.rate-limit.*`, master switch `RATE_LIMIT_ENABLED`): `login`/`register` 10 per IP, `refresh`/`logout` 30 per IP, `transfers` 30 per user, `topups` 30 per user. Over budget -> `429` `ProblemDetail` `code=RATE_LIMITED` + `Retry-After` header.
  - Disabled in the shared test context (`src/test/resources/config/application.yml`); `RateLimitIntegrationTest` enables it with small budgets.
  - Limitation: single-instance only; multiple instances would need a shared store (e.g. Redis).
  - Tests: `TokenBucketRateLimiterTest` (5), `RateLimitIntegrationTest` (2).
- **8.5 CSV export (Phase 3) — DONE**:
  - `GET /api/v1/transactions/export.csv?from=&to=&type=` (`200 text/csv`, `400`, `401`): same filters as the list, all pages, newest first, capped at `GetTransactionHistoryUseCase.MAX_EXPORT_ROWS` (50,000). Rows are streamed with a `RowCallbackHandler` (`LedgerEntryRepository.streamTransactions`) straight to the response inside one read-only transaction.
  - Format: UTF-8 with BOM (Thai notes open correctly in Excel), CRLF, columns `created_at,type,direction,amount,balance_after,counterparty_email,note,reference_id,entry_id`; text cells RFC 4180-quoted and formula-prefixed (`= + - @`) cells neutralized with `'` (`TransactionCsvWriter`).
  - CSV headers are committed only when the first row (or the empty-file header) is written, so validation errors still return `ProblemDetail`. `from > to` now returns `400`.
  - Frontend: `WalletApiService.exportTransactionsCsv()` (blob, through the auth interceptor) + **Export CSV** button in `HistoryComponent` using the current type/date filters.
  - Tests: `TransactionCsvExportIntegrationTest` (4), `TransactionCsvWriterTest` (3), frontend service + component specs (+2).
- **8.6 Admin freeze/unfreeze & audit log view (Phase 3) — DONE**:
  - Security: `/api/v1/admin/**` requires `ROLE_ADMIN` (from the JWT `role` claim); `403` now returns `ProblemDetail` `code=FORBIDDEN` (shared `writeProblem` with the `401` entry point).
  - `GET /api/v1/admin/wallets?email=&status=&page=&size=` — wallets joined with owners; email is a case-insensitive substring match with LIKE wildcards escaped.
  - `PATCH /api/v1/admin/wallets/{walletId}/status` body `{ "status": "ACTIVE|FROZEN", "reason": "..." }` -> `ChangeWalletStatusUseCase`: locks the wallet `FOR UPDATE` (serializes with in-flight top-ups/transfers), idempotent for the current status, writes `WALLET_FROZEN` / `WALLET_UNFROZEN` audit with `{from,to,reason}` metadata. `400` invalid status/blank reason, `404 WALLET_NOT_FOUND`.
  - `GET /api/v1/admin/audit-logs?action=&entityId=&from=&to=&page=&size=` — newest first with actor email; `metadata` is returned as a JSON object (`@JsonRawValue`).
  - Migration `V3__admin_audit_indexes.sql`: `(action, created_at DESC)` and `(entity_id, created_at DESC)` on `audit_logs`.
  - **API contract (additive)**: auth responses' `user` now include `role` (`USER`/`ADMIN`). Frontend `UserSummary.role` is optional so sessions stored earlier still load.
  - Frontend: `AdminApiService`, `adminGuard`, `/admin` lazy route, `AdminComponent` (wallet search + status filter + freeze/unfreeze with required reason, audit log with action filter and pagination), Admin nav link shown only for admins (desktop + mobile).
  - Admin accounts: `admin@wallet.demo` from the dev seeder, or `UPDATE users SET role = 'ADMIN' WHERE email = ...` then log in again (role is a JWT claim).
  - Tests: `AdminIntegrationTest` (4), `admin.component.spec.ts` (2), `adminGuard` spec (+1).
- **8.7 Docker images & Prometheus metrics — DONE (uncommitted, awaiting review)**:
  - `backend/Dockerfile`: multi-stage (`eclipse-temurin:21-jdk` build -> `21-jre-alpine` runtime), layered jar, non-root user, healthcheck on `/actuator/health`; strips CRLF from `mvnw` for Windows checkouts.
  - `frontend/Dockerfile` + `nginx.conf`: Node 24 build -> `nginx:1.29-alpine`; proxies `/api/` to `backend:8080` (SSE stream unbuffered, 1h read timeout), SPA fallback, immutable caching for hashed assets; `/actuator` is not proxied.
  - `docker-compose.yml`: `backend` + `frontend` under the opt-in `app` profile (`docker compose --profile app up -d --build`, UI on `http://localhost:8088`); plain `docker compose up` still starts only Postgres + Kafka. Kafka gained an `INTERNAL://kafka:29092` listener for containers (host apps keep `localhost:9092`). `JWT_SECRET` comes from the environment / `.env` (see `.env.example`).
  - Metrics (`micrometer-registry-prometheus`, `/actuator/prometheus`, unauthenticated so the backend port must stay private): `wallet.transfers.completed` / `wallet.topups.completed` counters and `*.amount` summaries (recorded **after commit** via `TransactionSynchronization`, replays and rollbacks excluded, behind the `WalletMetrics` port), `wallet.outbox.pending` and `wallet.outbox.oldest.pending.age` gauges, `wallet.kafka.dlt.records{topic}`, `wallet.ratelimit.rejected{rule}`.
  - Repo hygiene: `.gitattributes` (LF for `*.sh` and `backend/mvnw`), `backend/mvnw` marked executable in the git index (was `100644`, which would make `./mvnw` fail in GitHub Actions).
  - Verified: both images build; backend container without `JWT_SECRET` exits with the jwt-secret failure analysis; `nginx -t` passes. The full containerized stack was **not** started (it would recreate the running dev Kafka container).
  - Tests: `WalletMetricsIntegrationTest` (1).
- **8.8 Scheduled transfers (Phase 3) — DONE (uncommitted, awaiting review)**:
  - Done: `V4__scheduled_transfers.sql`, `ScheduledTransfer` (recurrence anchored on `start_at`, missed occurrences skipped), `ManageScheduledTransfersUseCase` (create/list/pause/resume/cancel, max 20 open), `RunDueScheduledTransfersUseCase` (per-occurrence `REQUIRES_NEW` tx, `FOR UPDATE SKIP LOCKED`, idempotency key `sched-<id>-<epoch>`), `ScheduledTransferJob` (`wallet.scheduled-transfers.*`), `ScheduledTransferController` (`/api/v1/scheduled-transfers`), `HttpMessageNotReadableException` -> `400`.
  - Frontend: `ScheduledTransferApiService` + `ScheduledTransfersComponent` embedded under the Transfer screen (create form with `datetime-local` converted to a UTC instant, list with next run / run count / last error, pause / resume / cancel).
  - Tests: `ScheduledTransferTest` (5), `ScheduledTransferIntegrationTest` (6), `scheduled-transfers.component.spec.ts` (4).
- README updated for all of Step 8 (API table, guarantees, config env vars, containerized quick start, metrics).

### Step 9: Second backlog of 10 tasks (2026-12-19) — DONE (uncommitted, awaiting review)
- **9.1 CI E2E**: `.github/workflows/e2e.yml` builds both images, starts `docker compose --profile app` with ephemeral `JWT_SECRET` / `TOTP_ENCRYPTION_KEY`, runs Playwright against `:8088`, uploads the report and container logs on failure. Not yet run on GitHub (nothing pushed).
- **9.2 Login lockout**: `V5__login_lockout.sql` (`failed_login_count`, `locked_until`). 5 wrong passwords lock for 15 min (`LOGIN_MAX_FAILED_ATTEMPTS`, `LOGIN_LOCK_DURATION`) -> `423 ACCOUNT_LOCKED` + `Retry-After`; audits `LOGIN_FAILED` / `ACCOUNT_LOCKED`. Unknown email keeps the generic `401`. Trade-off: `423` tells an attacker who already made 5 attempts that the email exists.
- **9.3 Change password**: `POST /api/v1/me/password` (`422 CURRENT_PASSWORD_INCORRECT` / `PASSWORD_UNCHANGED`, never `401` so the client does not refresh) revokes every refresh token, audits `PASSWORD_CHANGED`. Frontend Account page; login shows "Password changed". Issued access tokens stay valid until expiry (15 min).
- **9.4 Daily transfer limit**: `V6` (`wallets.daily_transfer_limit`, index on `transfers(from_wallet_id, created_at)`), `DailyTransferLimitPolicy` checked under the sender lock, default `50000.00` per `Asia/Bangkok` day, `422 DAILY_LIMIT_EXCEEDED`; also applies to scheduled runs. `GET /wallets/me/daily-limit`, admin `PUT /admin/wallets/{id}/daily-limit` (audit `WALLET_DAILY_LIMIT_CHANGED`), admin "Daily limit" column, Transfer page shows remaining.
- **9.5 Reconciliation**: `ReconcileLedgerUseCase` (one REPEATABLE READ snapshot: balance vs credits-debits), `LedgerReconciliationJob` every 15 min (`RECONCILIATION_ENABLED`), gauges `wallet_reconciliation_mismatch_count` (-1 = not run) and `wallet_reconciliation_last_run_seconds`, ERROR log with wallet ids only, admin `POST /admin/reconciliation` + "Run check" card. Read-only: it never repairs.
- **9.6 Bank account / PromptPay recipients** (replaces email in the UI): `V7` (`payment_aliases`, `saved_recipients`, `transfers.recipient_display`, scheduled transfers get `recipient_type/bank_code/value`). 14 Thai banks in `wallet.banks` (application.yml) with account lengths (10 digits; GSB 12 or 15; GHB, BAAC 12) — from public non-bank sources. Phone `0[689]` + 8 digits (`+66` accepted). `RecipientDirectory` normalizes/resolves; `POST /recipients/lookup` (POST so numbers stay out of URLs; rate-limited) returns masked name. Transfers accept `recipient` or legacy `recipientEmail`; paying by alias never returns or shows the recipient's email (history shows `KBANK xxx-x-x4567-x` to the sender and the sender's full name to the recipient). Mock only: alias ownership is not verified. Frontend: shared `RecipientFieldsComponent` (type toggle, bank grid with icons, length counter), lookup + masked confirm card, saved recipients, Account "Receive money" linking. Icons: generated SVG badges in `frontend/public/banks/<code>.svg` (approximate brand colors, not official logos; replace the files to use licensed logos).
- **9.7 Notification inbox**: `V8__notifications.sql` (dedupe unique on user/type/reference). `TransferNotificationConsumer` stores "Money received" (sender full name, no emails) then pushes SSE. `GET /notifications`, `/unread-count`, `POST /{id}/read`, `/read-all`. Frontend bell with unread badge in sidebar and mobile header.
- **9.8 Admin reversal**: `V9` (`transfer_reversals` unique per transfer, `REVERSAL_IN/OUT` ledger types, transfer status `REVERSED`). `POST /admin/transfers/{id}/reversal` + `Idempotency-Key`, works on frozen wallets, `409 TRANSFER_ALREADY_REVERSED`, `422 REVERSAL_INSUFFICIENT_BALANCE`, audit + notifications to both users. Admin "Reverse transfer" on `TRANSFER_COMPLETED` audit rows; history labels Refund / Reversed. Not reflected in Kafka daily summaries (no outbox event for reversals).
- **9.9 Redis rate limiter**: `RateLimiter` interface; `RedisRateLimiter` (atomic Lua token bucket, Redis server clock, keys expire 2 min, fails open + `wallet_ratelimit_store_errors_total`) when `RATE_LIMIT_STORE=redis`; in-memory stays default. Compose adds `redis` and the containerized backend uses it.
- **9.10 TOTP 2FA + step-up**: `V10` (`user_totp` AES-GCM encrypted secret with `TOTP_ENCRYPTION_KEY`, `last_used_step` replay guard, hashed recovery codes, `mfa_challenges`). RFC 6238 implemented in `domain/model/Totp` (no library). Two-step login (`/auth/login` -> `mfaRequired` + challenge, `/auth/login/mfa`; 5 tries, 5 min, wrong codes count towards lockout). Step-up: with 2FA on, transfers and new schedules >= `MFA_STEP_UP_AMOUNT` (10,000) need `otp` (`403 MFA_REQUIRED` / `MFA_INVALID`), checked inside the transfer transaction after the idempotency replay check. Frontend: login code step, Account 2FA card with locally rendered QR (`qrcode` npm package), recovery codes shown once, OTP prompt on Transfer and Scheduled forms.
- Tests added: `AccountSecurityIntegrationTest` (5), `DailyLimitIntegrationTest` (3), `LedgerReconciliationIntegrationTest` (1), `PaymentAliasIntegrationTest` (6), `TransferReversalIntegrationTest` (4), `MfaIntegrationTest` (1, full lifecycle), `RedisRateLimiterTest` (4, Redis container), `TotpTest` (4, RFC vectors), `AesGcmSecretCipherTest` (2), notification assertions in `KafkaOutboxAndConsumersIntegrationTest`; frontend specs for change password, linked accounts, notification bell, two-factor, login MFA step, transfer bank picker / lookup / OTP, admin limit / reconciliation / reversal. E2E transfer now pays by SCB account number.
- New required env var: `TOTP_ENCRYPTION_KEY` (base64 of 32 bytes) outside the `dev` profile; added to `.env.example`, compose and the E2E workflow.

### Step 10: UX Polish, Profile (V12), Card 3DS + Webhook (V13) & Admin Backoffice — DONE
- **Bank Icons, Formatting & Navigation**:
  - Replaced placeholder bank SVGs with 14 Thai bank PNG logos + PromptPay (`frontend/public/banks/*.png`) and VISA/Mastercard/JCB SVGs (`frontend/public/cards/*.svg`).
  - Added standard Thai bank auto-dash formatting (`xxx-x-xxxxx-x`, GHB `xxx-xx-xxxxxx-x`, BAAC `xxx-x-xxxxx-xxx`, GSB `xxxx-xxxx-xxxx`) with strict digit cap in `RecipientFieldsComponent` + `recipient-draft.spec.ts`.
  - Upgraded `AppShellComponent` to Modern Banking App Bar (Desktop Top Navigation Bar + 5-tab Mobile Bottom Banking Tabbar with centered `Transfer` CTA).
  - Upgraded History date filter with `flatpickr` calendar + 24h time picker + Quick Period pills (`Today`, `Last 7 days`, `Last 30 days`, `This month`).
  - Refactored Transfer Confirm to show Sender & Recipient profile avatars + bank badge, opening an OTP Verification Modal with floating Mock Email push banner + `TransferSessionService` persistence.
  - Commented out PromptPay UI switcher until real QR scan is needed.
  - Added multi-tab `localStorage` session sync in `AuthService` to prevent false `REFRESH_TOKEN_REUSE_DETECTED` logouts.
- **User Profile (`V12__user_profile.sql`)**:
  - `GET/PUT /api/v1/me/profile` (`firstName`, `lastName`, `nickname`, `avatarUrl` resized to 256×256) + `ProfileComponent` on Account page + `avatarUrl` in `RecipientPreview`.
- **Credit Card Top-Up 3DS + Signed Webhook + Saved Cards (`V13__card_topup_webhooks.sql`)**:
  - `GET/DELETE /api/v1/cards`, `POST/GET /api/v1/topups/card/intents`, `POST /3ds/verify`, `POST /api/v1/webhooks/payment-gateway` (HMAC-SHA256 signature + replay window + idempotent settlement).
  - `CardTopupComponent` + `CardTopupSessionService` + floating 3DS email push banner on Dashboard (stacked below Available Balance).
  - Tests: `CardTopupWebhookIntegrationTest` (3 tests).
- **Admin Backoffice Separation & Transaction Monitor**:
  - Retail money endpoints enforce `hasRole("USER")`; `/api/v1/admin/**` enforces `hasRole("ADMIN")`; `GET /api/v1/admin/wallets` excludes `ADMIN` users; added `GET /api/v1/admin/transactions`.
  - Frontend: `userOnlyGuard`, Admin auto-redirect to `/admin`, dedicated `Admin Backoffice` nav, hidden `Receive money` on Admin Account, and `Monitor user transactions` table with direct `Reverse` action.
- **Verification**: Frontend **64/64 tests (18 files)**, ESLint, Prettier, `ng build` — **PASS**.

### Step 11: 11-Task Hardening, Risk & Ops Roadmap (V14) — DONE
1. **Frontend Tests & E2E**: Fixed `NG04002` unhandled route rejections in `transfer.component.spec.ts`, added `transfer-session.service.spec.ts`, updated `login`, `linked-accounts`, `scheduled-transfers` specs and `e2e/wallet-phase1.spec.ts` for OTP Modal (64/64 tests, 18 files).
2. **Checkpoint Commit**: Recorded Step 10 in `PROGRESS.md` and created checkpoint commit `c010472`.
3. **14 Thai Banks Seeder**: Upgraded `DevDataSeeder` to seed mock bank accounts for all 14 Thai banks (`user01`–`user11` + `alice`/`bob`/`charlie`) and excluded `admin@wallet.demo` from retail top-ups/transfers.
4. **Fail-Fast Webhook Secret**: Added `PaymentGatewayProperties` (validates `PAYMENT_WEBHOOK_SECRET` >= 32 bytes outside `dev`), removed fallback secret from `CardTopupUseCase`, updated `.env.example`, `docker-compose.yml`, `.github/workflows/e2e.yml`, and added `PaymentGatewayPropertiesTest`.
5. **Reversal Outbox & Kafka Daily Summary**: Added `wallet.transfer.reversed` (+ `.DLT`) in `KafkaConfig`, emitted outbox event inside `ReverseTransferUseCase`, and handled idempotent subtraction (`GREATEST(0, ...)`) in `DailySummaryConsumer`.
6. **Webhook Delivery Log & Replay (`V14`)**: Added `webhook_deliveries` table, logged every payment gateway webhook attempt in `CardTopupUseCase`, added `GET /api/v1/admin/webhooks` + `POST /api/v1/admin/webhooks/{deliveryId}/retry`, and built the **Payment Webhook Deliveries** table in Admin Console.
7. **Risk & Fraud Velocity Alerts (`V14`)**: Added `risk_alerts` table and `RiskAlertUseCase` (`HIGH_AMOUNT_RATIO` >= 80% daily limit, `VELOCITY_BURST` >= 3 transfers in 60s) wired into `TransferUseCase`, added `GET /api/v1/admin/risk-alerts`, `POST /dismiss`, `POST /freeze`, and built the **Risk & Fraud Alerts** queue in Admin Console.
8. **k6 Load & Concurrency Benchmark**: Added `k6/wallet-load-test.js` (opposite-direction `alice` ↔ `bob` deadlock test, idempotency replay test, and post-load `reconciliation` mismatch check) + `k6/README.md`.
9. **Prometheus + Grafana Observability Profile**: Added `prometheus` (`:9091`) and `grafana` (`:3006`) under `profiles: ["observability"]` in `docker-compose.yml`, plus `infra/prometheus/prometheus.yml` and pre-provisioned Grafana dashboard `infra/grafana/dashboards/digital-wallet.json`.
10. **Nginx Security Headers**: Hardened `frontend/nginx.conf` with `server_tokens off`, `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`, and `Content-Security-Policy`; verified `docker compose --profile app --profile observability config --quiet`.
11. **Monthly Statement PDF Export**: Added dependency-free pure-Java PDF 1.4 writer (`StatementPdfWriter`), `GET /api/v1/transactions/statement.pdf?month=YYYY-MM`, integration test (`RiskWebhookAndStatementIntegrationTest`), and month picker + **Download Statement PDF** button on History page.

### Still open after Step 8
- Playwright E2E re-run after Step 8: **3 passed**. Fixed a pre-existing strict-mode flake in `e2e/wallet-phase1.spec.ts` (`getByText('0.00')` also matched the 7-day chart totals; now targets `0.00 THB`). Live smoke on the dev stack: admin login role `ADMIN`, `403` for non-admin, CSV export, scheduled transfer create + cancel, logout then refresh -> `401`, `/actuator/prometheus` exposes `wallet_*` meters.
- Review, then commit Steps 7–9 (user asked not to commit) and push `main`; Steps 1–6 are already 6 local commits (`c0416d3`…`3002418`). Step 9 also needs `TOTP_ENCRYPTION_KEY` set wherever the app runs outside `dev`.

> **Windows test note**: if Kafka-backed tests fail with `Unable to establish loopback connection` / `Invalid argument: connect`, the JDK cannot create its AF_UNIX pipe in `%TEMP%`. Run with `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'` (create the folder first).

## Latest Verification Snapshot
- **Backend** (2026-12-19, Step 11 / V14): `.\mvnw.cmd spotless:apply checkstyle:check test "-Dtest=ArchitectureTest,PaymentGatewayPropertiesTest,TransferReversalIntegrationTest,CardTopupWebhookIntegrationTest,RiskWebhookAndStatementIntegrationTest"` -> **PASS** (0 Spotless/Checkstyle violations, ArchUnit 3/3, V14 Flyway migration applied cleanly on live Postgres 18 `:5439`).
- **Frontend** (2026-12-19, Step 11): `npm run lint`, `npm run format:check`, `npm test -- --watch=false` (**64 passed**, 18 files, 0 unhandled errors), `npm run build` -> **PASS**.
- **Infra**: `docker compose --profile app --profile observability config --quiet` -> **PASS**; `digital-wallet-postgres` (`:5439`) and `digital-wallet-kafka` (`:9092`) **healthy**.

## Remaining Build Order

### Phase 3 (Optional / If Time)
- Done in Step 8 (admin freeze & audit view, CSV export, scheduled transfers). No further build-order items.

## Git Commit Log (Local `main` — Not Pushed to GitHub Yet)
| Commit | Section | Summary |
|---|---|---|
| `4f1bebc` | Step 1 & CI/Sonar | `chore: scaffold monorepo, docker-compose, flyway V1, lint, and CI` |
| `d0d5fe8` | Step 2 (Auth) | `feat(auth): add JWT auth, refresh token rotation, and wallet creation` |
| `d55a0a2` | Step 3 (Top up) | `feat(topup): add idempotent top-ups and ledger recording` |
| `7e25367` | Step 4 & 5A (Transfer + History) | `feat(transfer): add concurrency-safe transfers, outbox events, and history API` |
| `b1eab15` | Step 7 (Phase 2 Kafka) | `feat(kafka): add outbox publisher, deduplicated consumers, DLT, SSE, and daily summary` |
| `299dd6b` | Dev Mock Data | `feat(dev): add idempotent dev mock data seeder (1,000 ledger entries)` |
| `925854c` | Step 5B & 6 (Frontend + E2E) | `feat(frontend): add Angular 22 Phase 1 & 2 UI, Tailwind v4 theme, SSE toast, chart, and Playwright E2E` |
| *(this commit)* | Docs & Multi-Agent | `docs: add multi-agent instructions and detailed commit progress log` |
