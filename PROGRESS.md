# Digital Wallet — Project Progress

Last updated: 2026-12-18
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

> **Windows test note**: if Kafka-backed tests fail with `Unable to establish loopback connection` / `Invalid argument: connect`, the JDK cannot create its AF_UNIX pipe in `%TEMP%`. Run with `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'` (create the folder first).

## Latest Verification Snapshot
- **Backend**: `.\mvnw.cmd spotless:apply checkstyle:check verify` -> **PASS** (`Tests run: 20, Failures: 0, Errors: 0`, 0 Spotless/Checkstyle violations, ArchUnit 3/3 pass, JaCoCo analyzed 86 classes).
- **Frontend**: `npm run lint`, `npm run format:check`, `npm test -- --watch=false` (`2 passed`), `npm run build` (`85.00 kB` gzipped initial + lazy feature chunks) -> **PASS**.
- **Playwright E2E (live full stack)**: `npx playwright test --reporter=list` -> **3 passed (4.0s)**.
- **Infra**: `docker compose up -d --wait` -> both `digital-wallet-postgres` (`:5439`) and `digital-wallet-kafka` (`:9092`) **healthy**.

## Remaining Build Order

### Phase 3 (Optional / If Time)
- Admin freeze wallet & audit log view, CSV export, scheduled transfer.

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
