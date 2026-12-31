# Digital Wallet — Project Progress

Last updated: 2026-12-31
Repository root: `C:\projects\digital-wallet`

## Frontend Image Optimization & Page Latency E2E Spec (2026-12-25)

- Resized and optimized all 15 bank PNG icons in `frontend/public/banks/` from `200×200` to `64×64` in-place (`263.9 KB -> 68.6 KB`, **74.0% reduction** while preserving `.png` paths and canvas receipt compatibility).
- Added `loading="lazy" decoding="async"` and explicit dimensions on list/picker `<img>` tags (`FavoritesComponent`, `LinkedAccountsComponent`, `ScheduledTransfersComponent`, `TransferComponent`, `RecipientAutocompleteComponent`, `RecipientFieldsComponent`) and enabled `gzip` compression in [nginx.conf](frontend/nginx.conf).
- Added [frontend/e2e/latency.spec.ts](frontend/e2e/latency.spec.ts) to measure `TTFB`, `DCL`, `Load`, `LCP`, `CLS`, and time-to-ready across all guest, user, and optional admin routes with configurable budgets and Markdown report attachment.

## Frontend RUM & ClickHouse OLAP Analytics (2026-12-25)

- Added zero-dependency Faro-compatible [FrontendTelemetryService](frontend/src/app/core/observability/frontend-telemetry.service.ts) (Core Web Vitals: TTFB/LCP/CLS/INP, route `page_view` events, and PII-redacted uncaught exceptions from `GlobalErrorHandler`) + [unit tests](frontend/src/app/core/observability/frontend-telemetry.service.spec.ts).
- Enabled Grafana Alloy `faro.receiver` (`:12347` → Loki) in [config.alloy](infra/alloy/config.alloy) and lazy-resolved nginx `/telemetry/faro` proxy in [nginx.conf](frontend/nginx.conf) (returns `204` cleanly when observability is off, zero CSP relaxation).
- Added optional [docker-compose.analytics.yml](docker-compose.analytics.yml) + [infra/clickhouse/init.sql](infra/clickhouse/init.sql) (ClickHouse native Kafka Engine consuming `wallet.transfer.completed` & `wallet.transfer.reversed` into `ReplacingMergeTree` and hourly `SummingMergeTree` rollups without PII or ETL services).
- Provisioned [clickhouse-datasource.yml](infra/grafana/analytics/clickhouse-datasource.yml) and two Grafana dashboards: [digital-wallet-frontend.json](infra/grafana/dashboards/digital-wallet-frontend.json) and [digital-wallet-analytics.json](infra/grafana/dashboards/digital-wallet-analytics.json) (zero duplicate monitoring or BI tools).

## Frontend skeleton loading across all pages (2026-12-25)

- Added reusable accessible [SkeletonComponent](frontend/src/app/shared/ui/skeleton.component.ts) (`app-skeleton`) with `list`, `cards`, `table`, `receipt`, `form`, `strip`, `balance`, and `inline` variants plus [unit tests](frontend/src/app/shared/ui/skeleton.component.spec.ts).
- Replaced plain `Loading…` text with skeletons while preserving existing `i18n` markers for screen readers across 8 components: `MailboxComponent`, `ReceiptComponent`, `ScheduledTransfersComponent`, `AdminWalletsComponent`, `AdminTransactionsComponent`, `AdminRiskAlertsComponent`, `AdminWebhooksComponent`, and `AdminAuditLogComponent`.
- Added skeleton loading states to 6 components that previously had no loading UI: `FavoritesComponent`, `TransferComponent` (balance strip), `ProfileComponent`, `LinkedAccountsComponent`, `TwoFactorComponent`, and `StatementJobsComponent`.
- Standardized existing `animate-pulse` placeholders in `DashboardComponent` and `HistoryComponent` to use `app-skeleton`.
- Verified: `npm run lint` (pass), Prettier check on all 18 changed files (pass), `npm run api:check`, `npm test -- --watch=false` (55 files / 242 tests passed), and `npm run build` (exit 0).

## Architecture diagrams update (2026-12-25)

- Updated [postgresql-erd.svg](docs/architecture/postgresql-erd.svg) from Flyway V23 to **Flyway V1–V27 + Notification V1** (33 tables, 35 foreign keys): added module schema labels, V24 keyed encryption markers (`[E]`), V25 monthly range partition metadata and composite `(id, created_at)` PKs on `ledger.ledger_entries` and `audit.audit_logs` (`[P]`), V26 `wallet_outbox` CDC publication on `shared.outbox_events`, V27 `session_started_at` on `identity.refresh_tokens`, and a dedicated separate-database group for `notification-postgres` (`notifications`, `mock_emails`, `processed_events`).
- Added [infrastructure.svg](docs/architecture/infrastructure.svg) detailing the Docker Compose topology across core + `--profile app`, optional overlays (`cdc`, `kafka-cluster`, `replica`, `pitr`, `backup`), and `--profile observability` + `docker-compose.monitoring.yml` exporters.
- Embedded and linked both diagrams in [README.en.md](README.en.md) and [README.th.md](README.th.md). No application code or migrations were changed.

## Bilingual documentation (2026-12-24)

[Choose a language](README.md) or open the [English README](README.en.md) or [Thai README](README.th.md). The [English walkthrough](docs/en/concepts.md) and [Thai walkthrough](docs/th/concepts.md) each link to 222 matching guides. Each page links directly to its counterpart. Source snippets, commands and shared architecture SVGs remain in their original form. Thai prose was translated with local model assistance and selectively reviewed. The Redis overview now describes the independent rate limiting and report cache settings.

Documentation checks resolved 6,228 local references, matched 888 excerpts against their source lines and rendered 456 Mermaid diagrams across both languages. No application or deployment changes were made. Application tests were not rerun for this documentation update.

## Illustrated concept guide (2026-12-24)

The README and [payment walkthrough](docs/en/concepts.md) link to 222 English [concept guides](docs/en/concepts/). Each guide includes a diagram, two source excerpts with line links and a practical check. The second review added 28 guides covering identity, browser sessions, API resilience, caching, data protection, reconciliation, payment policies and scheduling.

The third review added 31 [testing and CI guides](docs/en/concepts.md#testing-and-continuous-integration) and a comparison of the six GitHub Actions workflows. The README now distinguishes local checks, optional security stages and Cloud analysis. The workflows start temporary Compose environments and contain no staging or production deployment job.

The fourth review added 33 [database and infrastructure guides](docs/en/concepts.md#database-and-infrastructure). The README distinguishes the V23 diagram from V24 constraints and links to the Java migration at V19. The guides compare Compose options, PostgreSQL query paths, nginx routing, Kafka availability and recovery choices.

The fifth review added 34 [Angular guides](docs/en/concepts.md#angular-frontend) covering startup, routing, lazy loading, guards, forms, component communication, HTTP interceptors, RxJS, localization, responsive design and accessibility. The History guide now explains when a loading branch removes tracked elements.

The sixth review added 18 [Spring Boot guides](docs/en/concepts.md#spring-boot-backend) on startup, dependency injection, bean lifecycle, configuration, MVC, filters, validation, controller advice, AOP, transaction boundaries and scheduled work. Refreshed 15 older excerpts across 13 guides to match the working tree, including wallet row locking, outbox modes and nginx fallback handling.

All 39 targeted backend tests in nine classes passed with no skips. They covered transfer behavior, timing, ledger posting, login lockout, rate limits, exception responses and outbox wakeups. JaCoCo reported mismatched execution data for some classes. This was a targeted test run without a coverage assessment.

The seventh review added 17 [observability guides](README.en.md#observability) alongside the six existing tool guides. The [delayed notification walkthrough](docs/en/concepts.md#finding-a-delay) now links to all 23. The new pages cover Micrometer, target discovery, exporters, histograms, ECS logging, LogQL, retention, trace propagation and export, service objectives, burn rates, alert inhibition and runbook coverage. Refreshed 34 stale excerpts in 28 existing guides against the current checkout.

Six backend metrics, timing and tracing tests passed. Promtool checked six rule files and passed five fixture suites. Amtool validated the configuration and both severity routes. The runbook check covered 41 alerts. Alloy and Loki configuration checks passed, all six dashboard JSON files parsed and Compose resolved the application and observability profiles with the monitoring overlay. These checks did not exercise live delivery through the full stack.

The eighth review added 16 [Kafka and event-driven architecture guides](README.en.md#kafka-and-event-driven-architecture) and grouped 29 related pages. The [publisher comparison](docs/en/concepts.md#which-publisher-should-i-check) explains the meaning of published_at in each mode, duplicate delivery and how to investigate delays. The README sequence now separates notification storage from the wallet database.

All 15 targeted backend tests and 12 notification-service tests passed. Compose resolved the CDC and monitoring overlays together. An isolated PostgreSQL 18, Debezium 3.4 and Kafka 3.9.0 check used a minimal test table, the project slot script, V26 publication and connector registration. One committed CDC insert reached Kafka with X-Event-Id and traceparent. An application insert followed by an update and a rolled-back CDC insert produced no additional record during the check. This exercise did not run the complete wallet stack or replay live dead letters.

The ninth review added 14 [Redis guides](README.en.md#redis-and-caching) and linked 21 related pages. The [outage comparison](docs/en/concepts.md#redis-and-caching) explains report fallback, per-instance budgets and missed broadcasts. Checked the Compose app profile and corrected the README refresh/logout default to 60 requests per minute per IP.

All 20 targeted backend tests and 13 notification-service tests passed. An isolated Redis 8 check with the Spring cache bean and a delayed LedgerTotals test double forced eight concurrent misses for one key. It observed eight calculations, no additional calculation on a warm hit and one after a three-second test TTL. This demonstrates a possible stampede under forced overlap. It does not measure production load or implement prevention.

Verified 2,437 local references across the README, walkthrough and guides, navigation through all 222 guides and 444 source excerpts. Parsed linked SVGs and rendered 225 Mermaid diagrams in headless Edge.

Frontend lint, formatting, API checks, 230 tests in 53 files and both localized builds passed. Existing Sass import and qrcode CommonJS warnings remain. Browser checks against nginx covered signed-out History redirects, localized validation, language switching and horizontal overflow. With mocked API responses at 375 and 1280 pixels, a delayed second History page replaced the original row while retaining both records after loading. These checks used no live backend.

The database review passed 37 targeted backend tests including migrations, database resilience, ledger reconciliation, Kafka consumers and a logical restore drill. Checked service resolution for the app profile and the Kafka, PITR and monitoring overlays. With nginx:1.29-alpine and built Angular assets, configuration validation passed. English and Thai history paths returned 200, a missing script returned 404 and a fingerprinted script received immutable caching.

In a disposable PostgreSQL 18 fixture, the backup and restore scripts verified the checksum and found zero balance mismatches. A timed PITR drill recovered two transfer markers and excluded the third. PowerShell 7.7.0 rejected the Docker archive lookup with default native argument handling. Scoped Legacy argument handling worked and is documented in [recovery choices](docs/en/concepts.md#recovery-choices). The scripts were unchanged. No user database was restored. The exercise did not cover simultaneous recovery of both services, a live broker failover or a rolling replacement.

Local checks for the third review passed 89 targeted backend tests (including outage and restore scenarios), 4 notification contract tests and 230 Angular tests. PIT killed 177 of 198 mutations (89%, threshold 85%). Angular line coverage was 85.28%. Backend formatting and style checks, frontend lint, format, API checks and build passed. The build reported Sass import deprecation and qrcode CommonJS warnings. Actionlint, Prometheus config and rule tests, Alertmanager configuration and runbook coverage passed.

This documentation change did not modify the applications or workflows. Full Java suites, browser E2E, k6, vulnerability scans and remote GitHub Actions or SonarQube Cloud results were outside this verification run.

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

### Step 8: Hardening & Phase 3 — DONE (8.1–8.6 in `c0416d3`…`3002418`, 8.7–8.8 in `c010472`)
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
- **8.7 Docker images & Prometheus metrics — DONE (`c010472`)**:
  - `backend/Dockerfile`: multi-stage (`eclipse-temurin:21-jdk` build -> `21-jre-alpine` runtime), layered jar, non-root user, healthcheck on `/actuator/health`; strips CRLF from `mvnw` for Windows checkouts.
  - `frontend/Dockerfile` + `nginx.conf`: Node 24 build -> `nginx:1.29-alpine`; proxies `/api/` to `backend:8080` (SSE stream unbuffered, 1h read timeout), SPA fallback, immutable caching for hashed assets; `/actuator` is not proxied.
  - `docker-compose.yml`: `backend` + `frontend` under the opt-in `app` profile (`docker compose --profile app up -d --build`, UI on `http://localhost:8088`); plain `docker compose up` still starts only Postgres + Kafka. Kafka gained an `INTERNAL://kafka:29092` listener for containers (host apps keep `localhost:9092`). `JWT_SECRET` comes from the environment / `.env` (see `.env.example`).
  - Metrics (`micrometer-registry-prometheus`, `/actuator/prometheus`, unauthenticated so the backend port must stay private): `wallet.transfers.completed` / `wallet.topups.completed` counters and `*.amount` summaries (recorded **after commit** via `TransactionSynchronization`, replays and rollbacks excluded, behind the `WalletMetrics` port), `wallet.outbox.pending` and `wallet.outbox.oldest.pending.age` gauges, `wallet.kafka.dlt.records{topic}`, `wallet.ratelimit.rejected{rule}`.
  - Repo hygiene: `.gitattributes` (LF for `*.sh` and `backend/mvnw`), `backend/mvnw` marked executable in the git index (was `100644`, which would make `./mvnw` fail in GitHub Actions).
  - Verified: both images build; backend container without `JWT_SECRET` exits with the jwt-secret failure analysis; `nginx -t` passes. The full containerized stack was **not** started (it would recreate the running dev Kafka container).
  - Tests: `WalletMetricsIntegrationTest` (1).
- **8.8 Scheduled transfers (Phase 3) — DONE (`c010472`)**:
  - Done: `V4__scheduled_transfers.sql`, `ScheduledTransfer` (recurrence anchored on `start_at`, missed occurrences skipped), `ManageScheduledTransfersUseCase` (create/list/pause/resume/cancel, max 20 open), `RunDueScheduledTransfersUseCase` (per-occurrence `REQUIRES_NEW` tx, `FOR UPDATE SKIP LOCKED`, idempotency key `sched-<id>-<epoch>`), `ScheduledTransferJob` (`wallet.scheduled-transfers.*`), `ScheduledTransferController` (`/api/v1/scheduled-transfers`), `HttpMessageNotReadableException` -> `400`.
  - Frontend: `ScheduledTransferApiService` + `ScheduledTransfersComponent` embedded under the Transfer screen (create form with `datetime-local` converted to a UTC instant, list with next run / run count / last error, pause / resume / cancel).
  - Tests: `ScheduledTransferTest` (5), `ScheduledTransferIntegrationTest` (6), `scheduled-transfers.component.spec.ts` (4).
- README updated for all of Step 8 (API table, guarantees, config env vars, containerized quick start, metrics).

### Step 9: Second backlog of 10 tasks (2026-12-19) — DONE (`c010472`)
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

### Step 10: Transfer Email OTP (V11), UX Polish, Profile (V12), Card 3DS + Webhook (V13) & Admin Backoffice — DONE (`c010472`)
- **Transfer Email OTP, Mock Mailbox & Favorites (`V11__otp_mailbox_favorites.sql`)**:
  - `transfer_otp_challenges`: per-transfer one-time code (only SHA-256 `code_hash` stored), bound to a recipient + amount `fingerprint`, short `reference`, expiry, attempt counter, `consumed_at`.
  - `mock_emails`: simulated outgoing email (nothing is sent); shown in the `/mailbox` page (`MailboxComponent`) and as the floating "Mock Email" push banner.
  - `favorite_transfers` (recipient type / bank / value, amount, note, nickname) via `FavoritesUseCase` + `FavoriteController`; `transfers` gained `recipient_type`, `recipient_bank_code`, `recipient_value` (sender-only) so a past transfer can be saved as a favorite.
  - Tests: `TransferOtpIntegrationTest`; favorites create/list/delete in `PaymentAliasIntegrationTest`; mailbox read in `CardTopupWebhookIntegrationTest`; frontend `favorites.component.spec.ts`, `receipt.component.spec.ts`.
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

### Step 11: 11-Task Hardening, Risk & Ops Roadmap (V14) — DONE (`67b302f`)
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

### Still open (as of 2026-12-19, Step 12)
- **Push**: local `main` is **8 commits ahead** of `origin/main` (`9738efe`); `c0416d3`…`67b302f` are not on GitHub yet, so the Step 9 E2E workflow (`.github/workflows/e2e.yml`) and CI have never run on these changes.
- **Steps 12 and 13 are uncommitted** (user asked not to commit yet).
- **Env vars outside `dev`**: `JWT_SECRET`, `TOTP_ENCRYPTION_KEY` (base64 of 32 bytes), `PAYMENT_WEBHOOK_SECRET` (>= 32 bytes) — all fail fast at startup when missing.
- **Local dev launcher**: `.claude/launch.json` (untracked) defines `backend-dev` (runs `backend/target/wallet-0.0.1-SNAPSHOT.jar` with the `dev` profile and the AF_UNIX `JAVA_TOOL_OPTIONS` workaround, `:8080`) and `frontend` (`npm start`, `:4200`).

> **Windows test note**: if Kafka-backed tests fail with `Unable to establish loopback connection` / `Invalid argument: connect`, the JDK cannot create its AF_UNIX pipe in `%TEMP%`. Run with `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'` (create the folder first).

## Latest Verification Snapshot
- **Full gate** (2026-12-19, Step 13): `scripts/verify-all.ps1` in one run — every step **PASS**:
  - Infra: compose config, `promtool check config` (11 rules), Postgres / Kafka / Redis healthy (Redis on 6380; `storepilot-redis` owns 6379).
  - Backend: Spotless + Checkstyle 0 violations; `verify` **169 tests, 0 failures** (ArchUnit, Testcontainers PG 18 + Kafka + Redis, OpenAPI snapshot, JaCoCo); PIT **90 %** (168/186, threshold 85 %).
  - Frontend: lint, format:check, `api:check`, unit tests **94 passed (24 files)**, production build.
  - E2E on `docker compose --profile app` (:8088): Playwright **10 passed, 1 skipped** (admin a11y needs `E2E_ADMIN_*`; passes against the dev stack).
- A previous run failed once because the `apache/kafka-native:latest` Testcontainer exited on start (61 context errors, no code change needed; re-run green). Pinning that image tag is worth doing. **Fixed 2026-12-22:** it segfaulted again in CI, so tests now use the JVM image `apache/kafka:3.9.2` (3.9.0, used in `docker-compose.yml`, rejects the Testcontainers listener).
- Step 12 k6 numbers still apply (`k6/RESULTS.md`); not re-run after Step 13.

## Remaining Build Order

### Phase 3 (Optional / If Time)
- Done in Step 8 (admin freeze & audit view, CSV export, scheduled transfers). No further build-order items.

### Step 12: Third backlog — quality gates, invariants, async risk, contract (V15) — DONE (uncommitted, user asked not to commit)
Done small -> big. API contract change is additive only (`ReconciliationReport` gained fields; audit-log `metadata` now documented as an object, which it always was on the wire).
1. **T7 Prometheus alert rules**: `infra/prometheus/alerts.yml` (10 rules: `LedgerReconciliationMismatch`, `LedgerInvariantViolation`, `LedgerReconciliationStale`, `OutboxPublisherLagging`, `OutboxBacklogGrowing`, `KafkaDeadLetterRecords`, `WalletBackendDown` (absent of any healthy target), `RateLimitStoreErrors`, `HighServerErrorRate`, `HighP95Latency`), loaded via `rule_files` + compose mount; Grafana dashboard v2 adds "Double-entry Invariant Violations" and "Firing Alerts" (`ALERTS{alertstate="firing"}`) panels. Enabled `management.metrics.distribution.percentiles-histogram.http.server.requests` so the existing p95 panel and the latency alert actually have buckets. `promtool check config` passes.
2. **T4 Expired data cleanup**: `PurgeExpiredDataUseCase` + `ExpiredDataRepository` / `JdbcExpiredDataRepository` + `ExpiredDataCleanupJob` (`adapter.in.scheduling`, cron `wallet.cleanup.cron` 03:45). Deletes `transfer_otp_challenges` and `mfa_challenges` expired longer than `CHALLENGE_CLEANUP_GRACE` (PT24H) and `mock_emails` older than `MOCK_EMAIL_RETENTION` (P30D), batches of 1,000 with `FOR UPDATE SKIP LOCKED`; config validated at startup. `V15__cleanup_indexes.sql` adds `idx_transfer_otp_expires`, `idx_mock_emails_created`. Tests: `PurgeExpiredDataUseCaseTest` (4), `ExpiredDataCleanupIntegrationTest` (1).
3. **T2 Local CI parity**: `scripts/verify-all.ps1` (PS 5.1): compose config + promtool + infra health, backend `spotless:check checkstyle:check verify` + PIT, frontend lint / format / `api:check` / tests / build, then E2E on `docker compose --profile app` (:8088) with ephemeral secrets when no `.env`; summary table, exit 1 on any failure; `-Skip*`, `-Fix`, `-KeepStack`, `-CleanInstall`, `-SkipMutation`. Never runs `down -v` (dev volume survives). Compose Redis host port is now `${REDIS_HOST_PORT:-6379}`; the script picks a free port when another stack owns 6379 (here: `storepilot-redis`).
4. **T5 Double-entry invariants**: `ReconcileLedgerUseCase` now also reports `invariants[]` (`TRANSFER_PAIRS`, `REVERSAL_PAIRS` incl. `REVERSED` status vs reversal row, `TOPUP_CREDITS`, `SYSTEM_TOTAL` = sum of balances vs sum of top-ups) plus `totalWalletBalance` / `totalTopups`, all in the same REPEATABLE READ snapshot; `consistent()` requires both. New gauge `wallet_ledger_invariant_violations` (-1 until first run); ERROR log per violated invariant (ids/counts only). Admin card shows OK / count chips and totals. Tests: new case in `LedgerReconciliationIntegrationTest` (orphan TRANSFER_IN + uncredited top-up, baseline-relative), admin spec updated.
5. **T3 Accessibility gate**: `@axe-core/playwright` + `e2e/accessibility.spec.ts` (WCAG 2.1 A/AA, fails on serious/critical): login, register, dashboard, transfer form, confirm, OTP modal, history, account; admin when `E2E_ADMIN_EMAIL`/`E2E_ADMIN_PASSWORD` are set. Fixed: `text-emerald-600` money/credit text (3.65:1) -> `text-emerald-700` app-wide; History "Export CSV" / "Download Statement PDF" `aria-label`s now contain the visible text. 3/3 passed against the dev stack (incl. admin).
6. **T9 Mutation testing**: `-Pmutation` profile (`pitest-maven` 1.31.0 + junit5 plugin 1.2.3, STRONGER mutators, unit tests only) on `RequestHashUtil`, `TopupUseCase`, `DailyTransferLimitPolicy`, `StepUpPolicy`, `RiskAlertUseCase`, `RefreshTokenUseCase`, `PurgeExpiredDataUseCase`, `DailyLimitStatus`, `ScheduledTransfer`, `Totp`, `OutboxCleanupJob`; threshold **85 %**. New unit tests: `TopupUseCaseTest` (7), `DailyTransferLimitPolicyTest` (4, Bangkok day boundary), `StepUpPolicyTest` (6), more `TotpTest` (RFC 4648 vectors, drift window). PIT found a real gap: the expired-refresh-token test passed only because the user lookup mock was empty — fixed. Score 76 % -> 89 % (before adding `RiskAlertUseCase`). Remaining survivors are logging guards and a dead back-walk loop in `nextOccurrenceAfter` (UTC never overshoots). Backend CI runs it and uploads `pit-reports`. Windows: needs `-Djava.io.tmpdir=C:\tmp\pit` + `TEMP/TMP` (minion Unix socket), handled by `verify-all.ps1`.
7. **T6 OpenAPI contract**: `OpenApiContractSnapshotTest` (part of `verify`) compares sorted `/v3/api-docs` (servers removed) with `docs/openapi.json`; on mismatch it lists BREAKING (removed operation / schema / property, changed type, newly required) vs additive changes. Update: `-Dopenapi.snapshot.update=true`. Frontend: `npm run api:generate` (`openapi-typescript@7.13.0` via npx — its peer is TS 5 and the project is on TS 6, so it is not a devDependency) -> `src/app/core/models/api-schema.d.ts` (lint/prettier ignored); `api-contract.ts` asserts at type level that 30 hand-written models only use properties the backend sends with the same primitive kind; `npm run api:check` (`--check` + `tsc -p tsconfig.contract.json`) in frontend CI and verify-all. Caught a real drift: audit-log `metadata` (`@JsonRawValue`) was documented as `string`; now `@Schema(types = {"object"})`.
8. **T8 Async risk alerts**: `TransferUseCase` no longer calls `RiskAlertUseCase`; new `RiskAlertConsumer` (`wallet-risk-group`) on `wallet.transfer.completed`, deduplicated via `processed_events` in the same transaction as the alert inserts. `evaluateTransfer(..., occurredAt)` looks up the custom daily limit itself and counts velocity in `[occurredAt-60s, occurredAt]` (`RiskAlertRepository.countTransfersBetween`), so lag/replays give the same result. Tests: `RiskAlertUseCaseTest` (5), `RiskWebhookAndStatementIntegrationTest` now waits for the alert of its own transfer and replays the same outbox event through the consumer (no second alert).
9. **T10 Portfolio polish**: README "Architecture" section with 3 Mermaid diagrams (component view, transfer + outbox + consumers sequence, reversal sequence; rendered OK with Mermaid 11), new guarantees 13–14, config/env table, metrics/alerts, verification commands. k6 run recorded in `k6/RESULTS.md` (0 deadlocks, transfer p95 122 ms, 245/245 replays identical, ledger + pairs balanced; 9/9,167 failures were Docker Desktop `dial: i/o timeout`). Fixed k6 default `DEMO_PASSWORD` (`Password123!` -> seeder's `DemoPass123!`) and added a post-load double-entry check. `.claude/launch.json` gained `backend-dev-loadtest` (`RATE_LIMIT_ENABLED=false`).
10. **T1 Full verification gate**: all gates green, see "Latest Verification Snapshot" (also fixed the frontend image healthcheck, `frontend/Dockerfile`).

### Step 13: Error handling & resilience (2026-12-19) — DONE (uncommitted, user asked not to commit)
Findings that motivated it: `handleUnexpected` logged nothing; `IllegalArgumentException` text reached clients; framework exceptions fell through to 500; no DB timeouts and DB outages / unique races were 500s; frontend had no central error handling (25 silent `error: () => ...` callbacks, nothing for offline / 429 / 5xx); Redis (rate limiting only — no cached business data, so no stale-data risk; buckets `PEXPIRE` 120 s, command timeout 500 ms) made `/actuator/health` 503 when down and added up to 500 ms per request while slow. Done in the order 1-2, 3, 4-5, 6, 7, 9, 10, 8.
1. **500 logging + no leaking text**: `handleUnexpected` logs the stack trace (method, path; `requestId` via MDC; never bodies). New `domain.exception.InvalidInputException` (extends `IllegalArgumentException`) for the 27 intentional validation throws (message returned); any other `IllegalArgumentException` -> generic 400 + WARN log. Type mismatch names only the parameter (no `java.*` types).
2. **Framework exceptions**: `NoResourceFoundException` 404 `NOT_FOUND`, 405 `METHOD_NOT_ALLOWED` + `Allow`, 415 `UNSUPPORTED_MEDIA_TYPE`, 400 `MISSING_PARAMETER`; SSE `AsyncRequestTimeoutException` / `AsyncRequestNotUsableException` swallowed (committed event stream). Tests: `GlobalExceptionHandlerTest` (unit, logback `ListAppender`), `ErrorHandlingIntegrationTest` (5).
3. **Redis out of readiness/liveness**: `management.endpoint.health.probes` + groups `liveness` (livenessState), `readiness` (readinessState, db), `dependencies` (db, redis; `validate-group-membership: false` because redis only exists when enabled); backend Docker HEALTHCHECK uses `/actuator/health/readiness`; `/actuator/health/**` permitted; `spring.data.redis.connect-timeout: 1s`. Test: `HealthProbesIntegrationTest` (Redis on port 1: readiness/liveness UP, dependencies + full health 503).
4. **Angular `GlobalErrorHandler`**: unwraps promise rejections, logs, toasts; failed lazy chunk after a deploy -> reload once (sessionStorage guard against loops), otherwise "new version" toast; HTTP errors left to the interceptor/components.
5. **Frontend error layer** (`core/errors/`): `describeHttpError` (one ProblemDetail parser: status, code, message, requestId, Retry-After, field errors), `errorInterceptor` (status 0 -> offline banner + toast, 429 -> countdown banner from `Retry-After`, 5xx -> toast with `requestId`, 403 `FORBIDDEN` -> toast; business 4xx left to the form; `SILENT_ERRORS` context for best-effort calls like logout), `ToastService` (dedupe, max 4, auto-dismiss, `reportUnlessGlobal`), `ConnectivityService`, `ToastHostComponent` in the root (role=alert/status). 16 silent load/update callbacks now report (admin x9, dashboard x2, history, mailbox, profile, saved cards); the rest are intentional best-effort or already show inline text. Login uses the shared parser.
6. **Database resilience**: Hikari `connection-timeout` 3 s, `connection-init-sql` `statement_timeout` 30 s / `lock_timeout` 5 s (`DB_*` env vars). `CannotCreateTransactionException` / `DataAccessResourceFailureException` -> 503 `SERVICE_UNAVAILABLE` + `Retry-After: 5`; lock / statement timeout / deadlock -> 503 `DATABASE_BUSY` + `Retry-After: 1`; untranslated `DataIntegrityViolationException` -> 409 `CONFLICT` (no SQL text). Finding: Spring 7 does not translate PostgreSQL `55P03` (lock_not_available), it arrives as `UncategorizedSQLException` — mapped by SQLState (55P03, 57014, 40P01, 40001). Flyway `init-sqls` deliberately not used (would leak session settings into pooled connections). Test: `DatabaseResilienceIntegrationTest` (row lock held elsewhere -> 503 in ~500 ms; retry with the same key credits exactly once).
7. **Degraded Redis limiter**: `RedisRateLimiter` circuit breaker (3 consecutive failures -> open 30 s, then one half-open probe; `RATE_LIMIT_REDIS_FAILURE_THRESHOLD` / `_OPEN_DURATION`), per-instance `TokenBucketRateLimiter` fallback (still limiting, reset when the circuit closes). Metrics `wallet_ratelimit_circuit_state`, `wallet_ratelimit_fallback_decisions_total`; alert `RateLimitCircuitOpen`. Tests: `RedisRateLimiterCircuitTest` (6, fake clock), `RedisRateLimiterTest` updated (degrades instead of fully open).
8. **Error-path E2E**: `e2e/error-paths.spec.ts` (route mocks): 500 toast with requestId + axe clean, 429 countdown, 403 toast vs 422 inline, 423 catalogued login message, offline banner + unknown top-up resolved once after reconnect. E2E stacks set `RATE_LIMIT_AUTH_PER_MINUTE=200` (suite registers many users from one IP; limiting itself is covered by `RateLimitIntegrationTest`). Fixed an admin `text-slate-400` contrast issue the a11y run found with real data.
9. **Error-code catalog**: `adapter.in.web.ApiErrorCode` (56 codes with status); `ApiErrorCodeCatalogTest` scans the sources so the enum can neither miss nor keep stale codes. `OpenApiConfig` customizer publishes `ProblemDetail` (code enum) and problem+json error responses on every operation (snapshot refreshed — additive). Frontend: `ApiErrorCode` = generated union, `ProblemDetail.code` typed with it (code comparisons compile-checked), message catalog typed `Partial<Record<ApiErrorCode, string>>`, contract check added for `ProblemDetail`.
10. **Client timeout + safe money retry**: `resilienceInterceptor` (innermost): `timeout({ each })` 15 s (60 s for CSV/PDF; a unit test caught that `first` never fires because HttpClient emits `Sent` immediately), retries GET/HEAD and `Idempotency-Key` writes up to 2x on status 0 / 502 / 504 / 503 with `Retry-After` <= 5 s (exponential back-off + jitter), never on 500; `NO_RETRY` opt-out. Transfer and top-up show "result unknown" after a dropped connection and re-send the same key ("Check transfer status"); backend checks the idempotency replay before OTP, so the retry needs no new code.
- Tests added: backend `GlobalExceptionHandlerTest` (8), `ErrorHandlingIntegrationTest` (5), `HealthProbesIntegrationTest` (2), `DatabaseResilienceIntegrationTest` (1), `RedisRateLimiterCircuitTest` (6), `ApiErrorCodeCatalogTest` (2); frontend `http-error`, `error.interceptor`, `toast.service`, `global-error-handler`, `error-messages`, `resilience.interceptor` specs + transfer "result unknown" case; Playwright `error-paths.spec.ts` (5).

### Step 14: Fourth backlog — security, data integrity, ops & UX (2026-12-19) — 7/10 DONE (uncommitted, user asked not to commit)
Order small -> big: 6, 1, 2, 3, 4, 8, 10, 9, 5, 7. Everything must be verifiable locally (no push needed).
**Status (2026-12-19, resumed):** DONE in this session — T6, T1, T2, T3, T4, T8, T10. NOT STARTED (open for other agents) — T9 PII encryption (next migration V18), T5 httpOnly refresh cookie + CSRF, T7 i18n (overlaps STEP_15_HANDOFF.md T15-09), README Step 14 section, full verify-all -Security.
- T1 verified: images rebuilt after the apk upgrade + lz4/snappy overrides -> Trivy HIGH/CRITICAL **clean** for backend and frontend; repo scan (`--offline-scan`) clean; ZAP baseline on :8088 **0 FAIL, 63 PASS, 4 WARN** (10049 cacheable content, 10055 CSP style-src unsafe-inline, 10063 Permissions-Policy, 90004 COEP) — candidates for nginx hardening; actionlint clean; npm audit 0 high (7 moderate, dev-only typescript-eslint/minimatch). OWASP Dependency-Check **not run locally** (first NVD download needs NVD_API_KEY to be practical; runs in security.yml).
- T10 verified: `ChaosIntegrationTest` 3/3 (Toxiproxy): DB cut -> 503 SERVICE_UNAVAILABLE + Retry-After in < 10 s and same-key retry credits once; black-holed DB cut by JDBC socketTimeout -> 503; Redis latency > command timeout -> circuit OPEN, auth keeps answering, CLOSED after half-open probe. Finding fixed: rollback failure (`TransactionSystemException`) masked the I/O error and produced 500; now SQLState 08 / socket errors in the cause chain -> 503. New `DB_SOCKET_TIMEOUT_SECONDS` (35).
- OpenAPI snapshot + `api-schema.d.ts` already contain /transactions/feed, traceId and audit-chain/verify (regenerated in this working tree); frontend lint, format:check, api:check, 94/94 tests pass.
1. **T6 Backup & restore drill**: `scripts/backup-db.ps1` / `restore-db.ps1` (`pg_dump -Fc` / `pg_restore` in the Postgres container) + Testcontainers drill test (dump -> restore into a fresh DB -> balances, row counts and double-entry invariants identical) + README runbook. (Replaces maker-checker: not needed for a single-admin mock backoffice.)
2. **T1 Security scanning (local first)**: `verify-all.ps1 -Security`: OWASP Dependency-Check (`-Psecurity`), `npm audit --audit-level=high`, Trivy image scan, ZAP baseline against the E2E stack, `actionlint` for workflows; same jobs in `.github/workflows/security.yml` (runs on GitHub once pushed).
3. **T2 Keyset pagination**: history cursor (`occurred_at`, `id`) instead of OFFSET, opaque cursor, index; frontend "Load more".
4. **T3 Kafka event contracts**: JSON Schema per topic in `docs/events/`, producer + consumer tests validate payloads against it.
5. **T4 Tamper-evident audit log**: SHA-256 hash chain on `audit_logs` (prev_hash, hash), verifier use case + admin endpoint + alert metric.
6. **T8 OpenTelemetry tracing**: Micrometer Tracing (OTel bridge) across HTTP -> outbox -> Kafka consumers, trace id in logs and ProblemDetail, optional Jaeger in the observability profile.
7. **T10 Chaos tests**: Toxiproxy Testcontainers for Postgres / Redis / Kafka latency and cuts; assert 503 / degraded limiter / outbox catch-up and no double credit.
8. **T9 PII encryption & retention**: encrypt phone / national-id-like profile fields at rest (AES-GCM, blind index for lookup), mask in admin views and logs, retention purge for closed data.
9. **T5 httpOnly refresh cookie + CSRF**: refresh token moves from JS storage to `HttpOnly; Secure; SameSite=Strict` cookie scoped to `/api/v1/auth`, double-submit CSRF token on refresh/logout, access token in memory only.
10. **T7 Thai/English i18n**: runtime language switch (th/en), translated UI and error catalog, locale-aware money/date formatting, persisted preference.

### Step 15: Angular & Spring Boot advanced concepts (2026-12-19) — 12/12 DONE with noted gaps (uncommitted, user asked not to commit)
Backlog and per-task notes (Thai): [STEP_15_HANDOFF.md](STEP_15_HANDOFF.md). Done in phase order A→E.
- **A Pipes & Directives**: `ThbCurrencyPipe` / `formatThb` everywhere incl. PNG; `*appHasRole`; `core/permissions` (capability vs permission services, `*appBrowserCapability`, `[appPermissionState]`); receipt Save As / Share (`ReceiptExportService`); desktop notifications (`DesktopNotificationService`, Account card).
- **B RxJS**: `GET /recipients/saved?q&bankCode&limit` (owner-scoped) + `createRecipientSearch` (marble-tested) + accessible `RecipientAutocompleteComponent` in Transfer.
- **C NgRx 22.0.1**: wallet store (facade, session reset, stale-answer guard, masked DevTools) and history store (Entity, switchMap/exhaustMap on the Step 14 cursor feed).
- **D i18n**: `@angular/localize`, Thai build under `/th/` (nginx), language switcher, `npm run i18n:th` with missing-translation failure (build fails on an untranslated marker); **430 messages** translated across all in-scope pages incl. TS-generated text, PNG receipt and an ICU plural; `e2e/i18n.spec.ts` (Thai Login → Transfer → Receipt, switch to EN on the same route, no overflow at 375px). Findings fixed: the nginx build never applied the main stylesheet (CSP blocked Angular critical-CSS inline script → `inlineCritical: false`), Google Fonts blocked by CSP (`font-src` + fonts.gstatic.com), closed flatpickr widened History by ~194px on phones, stale E2E selectors after Steps 14/15, duplicate 5xx toast from the history store.
- **E Spring Boot**: `@TrackExecutionTime` + `ExecutionTimingAspect` (timer `wallet.usecase.duration`, includes commit); Spring Cache monthly summary (`/summaries/monthly`, Redis or memory, DB fallback, `wallet.cache.errors`); Spring Batch monthly statements (`V18`, restartable job, `/statements`, admin job history/retry + audit).
- **Migration numbering**: V18 is now used by Step 15 (Batch). Step 14 T9 (PII) must take the next free number (V19+).
- **Verification (2026-12-19)**: backend `spotless:check checkstyle:check verify` exit 0 — **195 tests, 0 failures** (ArchUnit, Flyway V18, OpenAPI snapshot, JaCoCo); frontend lint, format:check, api:check, **135 tests (35 files)**, production build with en-US + th. Docker E2E (after T15-09): Playwright **12 passed, 1 skipped** (admin a11y needs `E2E_ADMIN_*`) on `docker compose --profile app` :8088, incl. the Thai build. Not run: PIT.
- New env: `CACHE_STORE` (memory|redis, compose: redis), `CACHE_TTL`, `STATEMENTS_ENABLED`.

### Step 16: Frontend Clean Architecture (2026-12-20) — DONE (uncommitted, user asked not to commit)
Frontend only, no API or backend change. Guide: [docs/frontend-architecture.md](docs/frontend-architecture.md); rules mirrored in `AGENTS.md` ("Frontend Architecture Rules"). Behaviour unchanged: `data-testid`s, i18n ids and component specs kept.
- **Phase 1 Dependency direction**: `SessionCleanupService` (logout hook; `AuthService` no longer imports features); `SessionActions` / `sessionChanged` -> `core/session`; wallet store -> `core/state/wallet`; app shell -> `layout/`; favorites -> `features/dashboard/favorites`; HTTP services -> `core/api`; notifications -> `core/notifications`.
- **Phase 2 Enforcement**: local ESLint rule `architecture/boundaries` (`frontend/eslint/architecture-boundaries.js`, resolves relative paths like ArchUnit): layer graph, no feature -> feature, `core/api` only from `data/`, no DTOs in UI (except `auth`), `domain/` free of `@angular/*`.
- **Phase 3 data-access**: a facade (adapter) per feature; 18 components stopped calling HTTP services; `problemOf()` replaces 15 copies of ProblemDetail parsing.
- **Phase 4 Container / ui split**: `admin` 1,371 -> ~500 lines (7 `ui/` sections incl. one pager), `transfer` 1,010 -> ~600 (confirm, OTP modal, email banner), `card-topup` 776 -> ~480 (3DS step, result, saved cards, banner).
- **Phase 5 Screen rules as pure functions**: `features/*/domain/` (transfer rules, schedule time, history periods, admin rules, card brand, initials) + `shared/mock-email/otp-code.ts`.
- **Entities (AIS pattern, `C:\work projects\next-myais2-oda-presentation-customer-payment-billing`)**: `src/app/domain` (entities for 10 areas, `Either`, one `FailureEntity`, `PageEntity`, 9 repository interfaces split by area, 57 thin use cases, `IdempotencyKeyProvider`) and `src/app/data/repositories` (9 `RepositoryImpl` + DTO -> entity mappers, `toEither`, `withoutTrailingUndefined`). Composition root `injection.ts` (AIS `injection.dart`); the admin area is provided by its lazy route (`injection.admin.ts`, `admin.routes.ts`) to keep it out of the initial bundle. Error helpers and `GlobalErrorHandler` accept `FailureEntity`, so outcome-unknown, already-reported and business-code handling is unchanged. Out of scope on purpose: sign-in / session (`AuthService`, interceptors) and the SSE stream stay core infrastructure.
- **Verification (2026-12-20)**: frontend lint (incl. boundaries; RuleTester 48 cases), format:check, api:check, **179 tests (47 files)**, production build en-US + th (initial bundle 494 kB, under the 500 kB budget), `npm run i18n:th` (430 ids unchanged, Thai text unchanged). Manual run on the dev stack: top-up, card 3DS (success + simulated decline), transfer with OTP, rejected transfer over the daily limit (422 shown inline), history load more, account, mailbox, notifications, receipt, admin (pager, forms, filters; nothing frozen or reversed). Docker E2E (`verify-all.ps1 -SkipInfra -SkipBackend -SkipFrontend`, images rebuilt, :8088): Playwright **12 passed, 1 skipped** (admin a11y needs `E2E_ADMIN_*`), same as Step 15, incl. error paths and the Thai build. Not run this step: backend gates and PIT (no backend change).

## Git Commit Log (Local `main`)
`origin/main` = `9738efe`; the 8 commits after it are local only.

| Commit | Section | Summary | Pushed |
|---|---|---|---|
| `4f1bebc` | Step 1 & CI/Sonar | `chore: scaffold monorepo, docker-compose, flyway V1, lint, and CI` | yes |
| `d0d5fe8` | Step 2 (Auth) | `feat(auth): add JWT auth, refresh token rotation, and wallet creation` | yes |
| `d55a0a2` | Step 3 (Top up) | `feat(topup): add idempotent top-ups and ledger recording` | yes |
| `7e25367` | Step 4 & 5A (Transfer + History) | `feat(transfer): add concurrency-safe transfers, outbox events, and history API` | yes |
| `b1eab15` | Step 7 (Phase 2 Kafka) | `feat(kafka): add outbox publisher, deduplicated consumers, DLT, SSE, and daily summary` | yes |
| `299dd6b` | Dev Mock Data | `feat(dev): add idempotent dev mock data seeder (1,000 ledger entries)` | yes |
| `925854c` | Step 5B & 6 (Frontend + E2E) | `feat(frontend): add Angular 22 Phase 1 & 2 UI, Tailwind v4 theme, SSE toast, chart, and Playwright E2E` | yes |
| `49fbde3` | Docs & Multi-Agent | `docs: add multi-agent instructions and detailed commit progress log` | yes |
| `9738efe` | Docs | `docs: expand README with architecture, API, Kafka, mock data, and quick start` | yes |
| `c0416d3` | 8.1 | `feat(config): require JWT_SECRET at startup and add outbox retention cleanup` | no |
| `754d7b0` | 8.2 | `feat(auth): add logout endpoint and refresh token reuse detection` | no |
| `8697cc3` | 8.3 | `test: add backend and frontend unit tests for auth, hashing, outbox cleanup, and history` | no |
| `a0896b4` | 8.4 | `feat(security): add in-memory token bucket rate limiting for auth and money endpoints` | no |
| `f73fcbc` | 8.5 | `feat(history): add streamed CSV export of transactions with Excel-safe output` | no |
| `3002418` | 8.6 | `feat(admin): add wallet freeze/unfreeze and audit log console for ADMIN role` | no |
| `c010472` | 8.7–8.8, Step 9, Step 10 (V4–V13) | `feat: add V4-V13 features, card 3DS webhooks, profile, UX polish, and admin backoffice` | no |
| `67b302f` | Step 11 (V14) | `feat: complete 11-task hardening, risk alerts, webhook monitor, observability, k6, and PDF statement` | no |

## P0 observability (2026-12-19)
OBS-01. Loki 3.5.8 uses internal storage, 168h retention and a named volume. The isolated Compose readiness probe passed.

OBS-02. Alloy collects only the selected Compose project. Verified eight services including all five application containers, API correlation fields, JSON access logs and Alloy configuration validation.

OBS-03. Provisioned Wallet Loki and linked the logs dashboard. All 12 queries ran against Loki through Grafana. Prior logs survived a Loki restart.

OBS-04. Verified transfer and idempotent replay via Nginx with HTTP, wallet lock, two balance writes, outbox send and three consumer spans in Jaeger. Replay succeeded while Loki and Jaeger were offline. After recovery correlation passed. Synthetic bearer and query markers were absent from Loki. See [P0 setup](docs/observability/p0.md).

Isolated verification. P0-only backend passed 110 tests before the security response follow-up, then all 3 focused trace tests passed. Combined backend passed spotless:apply checkstyle:check verify (188 tests). P0-only frontend passed lint, 64 tests, build and formatting with LF. Combined frontend passed lint, 94 tests and build after regenerating stale API types in the test copy only. Three existing frontend files failed formatting. P1 and P2 deferred.

## P1 observability (2026-12-19)

OBS-05. Grafana 11.5 resolved the simulator service, searched the Jaeger API and rendered a 13-span transfer in Explore. Jaeger 2.20.0 retains the search endpoints missing in 2.23.0 and binds only to loopback.

OBS-06. Verified the Grafana span link resolves matching HTTP, outbox and Kafka logs and the Loki derived field links back to the same trace. Correlation IDs remain out of Loki labels.

OBS-07. Verified the dedicated PostgreSQL 18 monitoring role had no superuser or wallet table read access. The isolated lock drill recorded one blocker, one waiter, a 10.5s wait and 26 connections. All 14 panels and six rules passed.

OBS-08. On an isolated Kafka topic, the probe group reached 110 records of lag. Consuming all 110 returned the lag to zero. Verified 12 panels and four alert rules.

OBS-09. RedisDown fired during the isolated outage and cleared after restart. The rate limiter circuit opened then closed. Verified 12 Redis queries, five rules and promtool fixtures. [P1 runbook](docs/observability/p1.md). Working tree verification passed the regenerated API contract, frontend lint, formatting, 94 tests and production build, both Docker builds and the full 188-test backend verify. P2 remains on hold.

## Architecture documentation (2026-12-22)

Updated the [README](README.md) with Angular and Spring Boot package maps, a Clean Architecture transfer walkthrough, OTP policy and retry behavior. Verified 64 local README links and anchors, rendered all three SVG diagrams in Chrome and checked text bounds. Documentation only. Application tests were not rerun.

Added the [system overview](docs/architecture/system-overview.svg) to the README. Checked Compose and Grafana configuration, rendered the diagram in Chrome and validated the SVG and README links.

Added the [PostgreSQL ER diagram](docs/architecture/postgresql-erd.svg) and README relationship guide. Applied V1–V18 SQL to an isolated PostgreSQL 18.4 cluster and stopped it after catalog inspection. Chrome checks matched 32 tables, 37 foreign keys and 280 column descriptions. All 74 local README link occurrences resolved.

Added the [transfer sequence](docs/architecture/transfer-sequence.svg) to the README, separating the sender receipt from recipient SSE delivery and inbox fallback. Checked the implementation and rendered all six SVGs in Chrome. All 84 local README link occurrences resolved. Documentation only, no live transfer executed.

## Local commit and CI review (2026-12-22)

The [commit plan](COMMIT_PLAN.md) inventories the 467 original changes from `67b302f`. The local series includes the plan itself, the historical handoff and the Windows launch configuration. Earlier “uncommitted” notes describe those sessions. No remote publication is part of this milestone.

| Local check | Result on the combined changes |
| --- | --- |
| Backend | Spotless check, Checkstyle and Maven verify passed. All 195 tests ran with no failures, errors or skips. PIT killed 179 of 198 mutations (90%, minimum 85%). |
| Frontend | Clean install, lint, formatting, OpenAPI type check, 179 tests and production build passed. Thai extraction produced 430 translated messages with four duplicate-ID warnings. Regenerated catalogs differed only in source line references. |
| Browser | Playwright passed all 13 tests on isolated Compose images with temporary credentials and an admin fixture. This included the localized builds and accessibility tests. |
| Workflows and monitoring | actionlint passed. promtool validated the configuration, 13 wallet rules and 15 dependency rules. Dependency fixtures passed. |
| Dependencies | npm audit passed its high-severity threshold and reported seven moderate findings. The offline Trivy repository check passed with a Maven resolution warning. A separate secret scan passed. |
| Container images | Frontend passed. **Backend failed** the Trivy image gate on `tomcat-embed-core:11.0.27` ([CVE-2026-118028](https://tomcat.apache.org/security-11.html)). Trivy lists 11.0.29 as the fixed 11.x release. No suppression was added. Assess the dependency upgrade and rescan before merging. |

The local image result is a package finding. It does not establish whether the application's runtime configuration uses the affected RewriteValve feature. The GitHub-hosted workflows, SonarQube Cloud, OWASP Dependency-Check and ZAP were not run as part of this review. See [backend](.github/workflows/backend-ci.yml), [frontend](.github/workflows/frontend-ci.yml), [E2E](.github/workflows/e2e.yml), [security](.github/workflows/security.yml) and [Sonar](.github/workflows/sonar.yml) for the configured jobs and triggers.

## Security findings and SonarQube gate (2026-12-22)

Follow-up to the review above, on `codex/observability-stack`. It supersedes the failed backend image row.

**Changes**
- Tomcat 11.0.30 (CVE-2026-118028) and typescript-eslint 8.77.0 (clears the seven moderate npm findings).
- nginx sends one set of security headers on every route, with a per-request CSP style nonce instead of `unsafe-inline`.
- Idempotency keys use Web Crypto only. The `Math.random()` fallback is gone.
- `CacheConfig` uses `immediateWrites()`. Spring Data Redis wrote in the background, so a read after a refresh could be stale and failed writes skipped `errorHandler()`. This had made `MonthlySummaryCacheIntegrationTest` flaky.
- `AuditChainRow` and `MonthlyStatement` compare array content, and their `toString()` leaves out metadata, amounts and PDF bytes.
- TOTP stays on HMAC-SHA1 (RFC 6238). `java:S4790` is suppressed on `Totp.code` only.
- The nginx image runs as the `nginx` user on container port 8080 (host port stays 8088). CI installs npm packages with `--ignore-scripts`.
- Sonar now imports Angular LCOV (`npm run test:coverage`, new dev dependency `@vitest/coverage-v8`). Before this, all Angular code counted as uncovered.

| Local check | Result |
| --- | --- |
| Backend | Spotless, Checkstyle and verify passed, 199 tests. PIT killed 169 of 187 (90%, minimum 85%). |
| Frontend | `npm ci`, lint, format, API check, 218 tests and build passed. npm audit: 0 findings. |
| Browser | Playwright 14 of 14 on an isolated stack, admin accessibility included. |
| SonarQube (local Community, compared with `main` `9738efe`) | Gate passed: new coverage 82.0%, 0 new issues, 0.09% duplication. |
| OWASP Dependency-Check | Passed (CVSS 7 limit). One medium match, CVE-2026-54285, is for opentelemetry-js, not the Java jar. |
| Trivy, actionlint, ZAP | Repository and both images passed. ZAP: 0 failures, 1 warning (10049, `no-store` pages). |

**Open:** SonarQube Cloud checks pull requests through Automatic Analysis, over the whole repository and without coverage. `sonar.yml` stays skipped until `SONAR_PROJECT_KEY` and `SONAR_ORGANIZATION` are set. `plsql:CharVarchar` on V18 is a false positive (an Oracle rule on PostgreSQL) to mark in SonarQube Cloud. Dependency-Check runs weekly and on demand, not on pull requests, because the NVD download hits HTTP 429 without the optional `NVD_API_KEY` secret.

## Modular monolith (started 2026-12-22, branch `refactor/modular-monolith`)

The backend is one Maven module, one deployment and one database. Steps 13-23 took one module out as a service with its own database. Module rules are in `AGENTS.md` (Architecture Rules, 7).

| Step | Scope | State |
| --- | --- | --- |
| 1 | `ModuleArchitectureTest`: allowed dependencies, no cycles, no legacy use, no unknown packages | Done |
| 2 | `shared` and `audit` | Done |
| 3 | `notification` (pilot) | Done |
| 4 | `risk`, `scheduling`, `reporting` | Done |
| 5 | `identity`, `recipient`, `payment` | Done |
| 6 | `ledger`, `transfer` (with favorites and the daily limit) | Done |
| 7 | `admin`; error responses to `config.web`; the old layer packages are gone | Done |
| 7 | `ledger.api`: other modules use `ledger` only through it | Done |
| 7 | `audit.api`, `identity.api`, `notification.api` | Done |
| 7 | `recipient.api`, `transfer.api`, `payment.api`, `risk.api`, `reporting.api` | Done |
| 8 | `TableOwnershipTest`: one owner per table, no foreign writes | Done |
| 9 | No module reads another module's table, except the `admin` read model | Done |
| 10 | Refresh token in an `HttpOnly` cookie with CSRF protection on `/refresh` and `/logout` | Done |
| 11 | Phone and account numbers encrypted in the database (V19, Java migration), keyed index for lookups | Done |
| 12 | One PostgreSQL schema per module (V20); every query names it, checked by `TableOwnershipTest` | Done |
| 13 | `notification-service/`: inbox, SSE and mock mailbox as a separate application, fed by Kafka (V21) | Done |
| 14 | Backup, upgrade, restore and rollback drill with 4,165 transfers | Done |
| 15 | SonarQube, image and ZAP scans; two false positives annotated | Done |
| 16 | Rate limits in the notification service, shared by its instances through Redis | Done |
| 17 | `OutboxPump`: events go out right after their commit, the poll stays as the safety net | Done |
| 18 | Access token only in page memory; 10 s grace for a rotated refresh token (V22) | Done |
| 19 | Access tokens signed with RS256; the service checks them with `/.well-known/jwks.json` | Done |
| 20 | Emails encrypted in the outbox and Kafka | Done |
| 21 | One trace across Kafka, also while spans are not exported | Done |
| 22 | Several notification service instances: Redis Pub/Sub, nginx and Prometheus find them by DNS | Done |
| 23 | Own database for the service; `move-notification-db.ps1`; V23 drops the old empty tables | Done |

**Notes for the next steps**
- `identity` uses `ledger`: registering creates the wallet in the same transaction, and login returns its id. `SecurityConfig` stays in `config`; the JWT filter, token, password and cipher code moved to `identity`.
- `/api/v1/me/aliases` left `AccountController` for `PaymentAliasController` in `recipient`. The URL and API contract are unchanged.
- Favorites live in `transfer`: a favorite is copied from a sent transfer, so in `recipient` it would create a cycle.
- `GET /api/v1/wallets/me` joins a user and a wallet, so it lives in `identity`. `GET /api/v1/wallets/me/daily-limit` needs the day's transfers, so it lives in `transfer`. The URLs and API contract are unchanged.
- `ledger` reads no table of a higher module. `transfer`, `payment` and `identity` hand it what it needs through interfaces in `ledger.api`: `MovementSource` (reconciliation, in pages of 1,000 inside one snapshot), `TransferNotes` and `WalletOwners` (history, one lookup of each per page or per 500 exported rows).
- `risk` uses `ledger` for the daily limit override and to freeze a wallet, `transfer.api` `TransferActivity` for the velocity rule and `identity.api` for the email on an alert.
- `payment` holds every top-up (plain, card and webhook) and credits money through `ledger` in one transaction.
- No module uses legacy classes any more, so `TEMPORARY_LEGACY_DEPENDENCIES` is gone from the test. `RequestIdFilter` moved to `shared.config` because controllers of several modules read its MDC key.
- `GET /api/v1/transactions/statement.pdf` now lives in `reporting` (`TransactionStatementController`), so `ledger` will not depend on `reporting`; the URL and API contract are unchanged.
- Moving `MonthlySummary` makes entries already in the Redis report cache unreadable. The app then logs a warning, reads the database and replaces the entry (tested in `MonthlySummaryCacheIntegrationTest`).
- `PurgeExpiredDataUseCase` is split: `transfer` and `identity` each purge their own table with their own job, on the same `wallet.cleanup.*` settings (mock emails: in the notification service). The batch loop is `shared` `BatchDelete`.
- `notification-service` keeps the consumer group `wallet-notification-group`, so it goes on from the old offsets, and moves the old rows with a script. `wallet.transfer.completed` got an optional `senderName`, because the service cannot look users up. Emailed codes now go through the outbox and Kafka (kept one day), encrypted since step 20; `mock_emails` keeps them readable.
- `JdbcAdminQueryRepository` is a read model: it joins `wallets`, `users`, `audit_logs`, `ledger_entries` and `transfers`, because the back office filters and pages over the joined rows. It is the only class that may read another module's table (`TableOwnershipTest`), and it runs in read-only transactions.
- `GlobalExceptionHandler` and `ApiErrorCode` know every module, so they live in `config.web`.
- `ledger.api` holds `WalletAccounts`, `LedgerPosting`, `WalletStatusControl`, `TransactionHistory` and `LedgerReconciliation`. `LedgerPosting` needs the caller's transaction (`MANDATORY`) and wallets locked in it; the compiler cannot check that a wallet is locked. The top-up, transfer or reversal row is now inserted before the balance changes; the transaction and lock order are the same.
- `identity.api` gives out `UserAccount` (id, email, full name) instead of `User`, so no other module sees the password hash or can call `UserRepository`. `audit.api` has `AuditTrail` (append only) and `AuditChain`; `notification.api` has `UserNotifier` and `EmailSender`. `AuditLogView` moved to `admin`, its only user.
- `admin` and `scheduling` have no `api`, because no other module uses them. `RecipientInput` and `DailyLimitResponse` are web DTOs, but they are in an `api` because two modules use them in request or response bodies. The transfer OTP email no longer loads the recipient's avatar, which it never showed.
- `ApiErrorCodeCatalogTest` scans every `domain/exception` package, but lists `GlobalExceptionHandler`, `RateLimitFilter` and `SecurityConfig` by path. Update it when they move.

- The outbox uses a signal inside the process, not `LISTEN/NOTIFY`: `NOTIFY` takes a lock at commit that would make all commits wait for each other.
- Not covered: whoever steals a refresh token and uses it within 10 seconds of its rotation is not detected.

**Checks (steps 1-3):** backend verify passed, 207 tests (199 before, 8 new boundary tests). PIT killed 168 of 186 (90%), the same per class as `main`. The boundary tests failed as expected on deliberate violations.

**Checks (step 4):** backend verify passed, 214 tests (2 new boundary tests per module and 1 for old cache entries). PIT killed 168 of 186 (90%), unchanged.

**Checks (step 5):** backend verify passed, 220 tests (2 new boundary tests per module). PIT killed 168 of 186 (90%), unchanged.

**Checks (step 6):** backend verify passed, 231 tests (2 new boundary tests per module, and the purge tests split per module). PIT killed 169 of 193 (88%, minimum 85%): each of the three purge use cases now has the "log only if rows were deleted" branch that no test checks; it was in one class before.

**Checks (step 7, `admin`):** backend verify passed, 233 tests (2 new boundary tests). PIT unchanged at 169 of 193 (88%).

**Checks (step 7, `ledger.api`):** backend verify passed, 240 tests. PIT killed 176 of 200 (88%), including all 7 mutants of the new `LedgerPostingService`.

**Checks (step 7, `audit.api`, `identity.api`, `notification.api`):** backend verify passed, 250 tests (10 new boundary tests). PIT unchanged at 176 of 200 (88%).

**Checks (step 7, last `api` packages):** backend verify passed, 271 tests (21 new boundary tests: the rules now cover every module except `shared`). PIT unchanged at 176 of 200 (88%). Both Docker images build, and Playwright passed 14 of 14 (admin screen included) against the full stack on an empty database with seed data. Frontend unit tests and k6 were not run for steps 4-7; the frontend did not change.

**Checks (steps 8-13):** backend verify passed, 297 tests; notification service verify passed, 12 tests (Kafka to inbox, mailbox and SSE, duplicates, dead letters, foreign tokens, adopting existing tables). PIT killed 175 of 196 (89%). Frontend lint, format, api:check, 222 unit tests and both builds passed. Playwright passed 15 of 15 against the full stack with the separate service. k6 with raised limits: same transfer speed as before the modules, 0 deadlocks, ledger balanced (k6/RESULTS.md). Trivy found nothing in the dependencies. Not run: SonarQube, ZAP, image scans, and scripts/restore-db.ps1 after its change for schemas.

**Checks (steps 14-23):** backend verify passed, 310 tests; notification service 20; frontend lint, format, api:check, 230 unit tests and both builds. PIT killed 185 of 207 (89%). Playwright passed 15 of 15 with two notification service instances. SonarQube quality gate passed (82.4% coverage, no issues), ZAP 0 failures and 1 warning, images 0 HIGH/CRITICAL with a fix. Live test: with 2 and 3 instances every page got every update once; after killing one, the other delivered everything. One trace in Jaeger and Loki covers both applications. `move-notification-db.ps1`, backup and restore of the second database were run on a test stack. k6 found a deadlock between the summary consumer and transfers, now fixed; at full load transfers are about a quarter slower because events no longer pile up (k6/RESULTS.md).

### Steps 24-33: operations (2026-12-23 to 2026-12-24) — DONE

| Step | Result |
|---|---|
| 24 CI on push to `refactor/**` | actionlint clean; Sonar still analyses only `main` and pull requests (free plan) |
| 25 Takeover after a killed notification instance | 14.4-15.9 s for affected users (session timeout 15 s), about 2 s after a graceful stop, a few short 504s |
| 26 Monitoring of `notification-postgres` | checked live with `verify-observability.ps1 -Monitoring` |
| 27 Alertmanager, mock inbox, runbook | checked live: delivery, silence, consequences held back, "resolved" message |
| 28 JWT key by `kid`, `scripts/rotate-key.ps1` | live test below |
| 29 Encryption keys with key id, re-encryption (`V24`) | live test below (PII and message key; the 2FA key only in tests) |
| 30 Outbox sends a whole batch at once | **no faster transfers**: 139-169 iterations/s before and after. The limit is the wallet lock and the daily sum, see `k6/RESULTS.md` |
| 31 Several backends, `scripts/rolling-update.ps1` | live test below |
| 32 Point-in-time recovery (`docker-compose.pitr.yml`, `scripts/pitr-*.ps1`) | deleted rows restored in 7 s, balances match the ledger |
| 33 Three Kafka brokers (`docker-compose.kafka-cluster.yml`) | leader killed: no failed request, slowest code 13 s. Two killed: events wait, all sent 16 s after the restart, none twice |

**Live test (28, 29, 31):** with two backends and two services, the JWT, PII and message keys went through Prepare, Switch and Finish
with a rolling update after each. One session made about 4,500 transfers with emailed codes through Prepare and Switch, another
about 2,200 through Finish: no failed request, no ledger mismatch. The slowest request took 3.9 s.

**Decisions**
- The release before `V24` cannot read `v2:` values, so the update to it needs a stop. Later ones can be rolling.
- `PII_INDEX_KEY` and the audit chain key are not replaced: the hashes would all have to be computed again.
- One instance publishes the outbox at a time (advisory lock), so the order per user or transfer stays.
- No covering index for the daily sum: it only helps wallets with thousands of transfers a day.
- `FOR NO KEY UPDATE` on wallets was only an idea here; done in step 36.

**Checks (steps 24-33):** backend verify passed, 324 tests; notification service 21; PIT killed 177 of 198 (89%). Frontend lint, format, api:check, 230 unit tests and build passed. Playwright passed 15 of 15 with two backends and two services. A local SonarQube gave 0 issues, 0 hotspots and 82.4% coverage. Alert rule tests, runbook (31 alerts), actionlint and the Trivy repository gate are clean. Not run again: ZAP and the Trivy image scans.

### Steps 34-43: more operations (2026-12-24) — DONE

How to try each one, with all measurements: [docs/operations.md](docs/operations.md).

| Step | Result |
|---|---|
| 34 ZAP and Trivy image scans | see the checks below |
| 35 2FA key replaced on a running system | 5 secrets re-encrypted, 32 logins with codes worked; 3 logins failed because of an nginx race, now fixed |
| 36 Wallets locked with `FOR NO KEY UPDATE` | transfers not faster, up to 12% slower at full load; events handled much sooner (risk check: median 22.2 s to 4.7 s). The disk limits transfers, see `k6/RESULTS.md` |
| 37 `scripts/dead-letters.ps1` | list, replay and skip, checked live |
| 38 Backups proven by a restore (`docker-compose.backup.yml`) | a database with one wrong balance is refused |
| 39 Service level objectives, burn-rate alerts, dashboard | `docs/observability/slo.md`; rules tested with promtool |
| 40 Second PostgreSQL server (`docker-compose.replica.yml`) | asynchronous lost 158 of 1,110 confirmed transfers when network and primary failed together; synchronous lost none |
| 41 Monthly partitions of `ledger_entries` and `audit_logs` (`V25`) | the job creates three months ahead |
| 42 Debezium for the outbox (`V26`, `docker-compose.cdc.yml`) | works, but slower here: median 93-99 ms against 37 ms. The application stays the default |
| 43 Everything on kind (`infra/k8s`, `scripts/k8s.ps1`) | new version, killed pod and drained node under load: no failed request |

**Fixed on the way**
- nginx answered `502` when an instance disappeared during a rolling update. It now asks again, but only if nothing was sent yet,
  so a payment cannot run twice. The race itself was not reproduced with the fix; an isolated test covers the two halves.
- A database that shuts down gave `500`; it is now `503`.
- `pitr-restore.ps1` did not find the archive on PowerShell 7. The new lookup was run on 5.1 only.

**Decisions**
- A unique constraint on a partitioned table must contain `created_at`, so the audit chain check counts its rows instead.
- No automatic failover: with two servers neither can tell a dead partner from a broken network.
- The CDC overlay cannot be combined with the replica or PITR overlay.

**Checks (steps 34-43):** backend verify passed, 337 tests; notification service 21; PIT killed 177 of 198 (89%). Frontend lint, format, api:check, 230 unit tests and build passed. Playwright passed 15 of 15 with two backends and two services. A local SonarQube gave 0 issues, 0 hotspots and 82.6% coverage. ZAP 0 failures and 1 warning (Non-Storable Content); Trivy found nothing in the repository and the three images. Two rolling updates with 1,259 probes: no failure. All alert rule tests, runbook (41 alerts), actionlint, every Compose overlay and the Kubernetes manifests are clean. Not repeated after the last fixes: the live 2FA key replacement.

### Step 44: End idle and long sessions (2026-12-24) — DONE

- Before, a page left open stayed signed in for ever: the live updates renewed the session by themselves.
- `IdleSessionService` signs out after 15 minutes without mouse, touch or keyboard, in all tabs, and asks one minute before. A browser that was closed for longer asks for the password too. Requests do not count as activity.
- `V27`: `refresh_tokens.session_started_at` is copied at every renewal, and no token outlives `SESSION_MAX_SECONDS` (12 hours). Sessions that exist at the update count from then. An access token issued just before the end works for up to 15 more minutes.
- The idle limit is checked in the page only. A stolen refresh token is limited by the 12 hours and by reuse detection.
- Signing out in one tab now also closes the pages of the others. Before, they kept showing balances until the next request.

**Checks (step 44):** backend verify passed, 340 tests; PIT killed 178 of 200 (89%). Frontend lint, format, api:check, 238 unit tests and build passed. Playwright passed 16 of 16. Not run again: SonarQube, ZAP, image scans, k6.

### Step 45: Review of the work of 2026-12-25 (2026-12-26) — DONE

Checked live and fixed before committing:
- The analytics overlay stopped Grafana: a file cannot be mounted into a read-only folder.
- The hourly totals counted an event twice when Kafka delivered it twice. They are a view now (tested with a repeated event: 3 rows, 2 counted).
- `/telemetry/faro` took 1 MiB from anybody at any rate. Now 32 KB, and 5 a second per address.
- The text of the loading placeholder had no Thai version, and the latency test expected admins on the customer page.
- Prettier accepts Windows line endings now.

All 12 queries of the two dashboards return data, except INP and exceptions, which had none.

### Step 46: 2FA key replaced under load, again (2026-12-26) — DONE

The three failed logins of step 35 were blamed on an nginx race that was fixed afterwards. Repeated with the fix: 5 users signed in with 2FA during all three rolling updates, 30 logins, none failed. All 5 secrets have the new key and the audit chain is intact.

### Steps 47-48: Idle limit on the server, and signed-in devices (2026-12-26) — DONE

- `V28`: every refresh token knows its session, its device (user agent) and the last activity. Expired tokens are deleted every night; before, nobody did.
- The page reports the idle time with each renewal. The report can be a lie, so this protects a forgotten device, not a stolen token. Without a word for twice the limit, the session ends anyway. A user who only reads renews the token after ten minutes of activity.
- Access tokens carry the session (`sid`), and the backend looks it up at every request: one more indexed query. Signing out a device therefore works at once, except in the notification service (at most 15 minutes).
- Bug fixed on the way: a device that was signed out, for example by a password change, and then asked for a new token was taken for a thief, which ended all sessions of the user, the new one included. Only a token that was replaced counts as stolen now.
- The chaos test found that a database outage gave `500` from the new check in the filter; it is `503` now.

### Step 49: Forgotten password and email confirmation (2026-12-26) — DONE

- `V29` `identity.email_links`: links that work once (30 minutes for a password, one day for an address). Only the hash is stored. Check and use are one `UPDATE`, so of four calls at the same time one succeeds.
- These emails are real (SMTP, locally [Mailpit](http://localhost:8025)) and never in the in-app Mailbox: whoever holds a signed-in phone could take the account over with them. The event has a new field `outside` in its encrypted part. During the rolling update an old notification service would still show them in the Mailbox.
- The token is behind `#`, so it reaches no server log. The page view telemetry would have sent it; fixed. The address of the site is a setting, never the `Host` header.
- `forgot` always answers `202`, and the work happens after the answer. Signing in with an unknown email takes as long as with a wrong password now. Medians of 40 calls: login 156 against 151 ms, forgot 21 against 23 ms.
- A new password ends all sessions, removes the lock after wrong passwords and keeps 2FA on.
- Still visible: registering tells that an address is taken, and only an existing account can answer "locked". Both are limited to 10 calls a minute per address. Closing the first needs a registration that continues in the email.
- An unconfirmed address blocks nothing; the account page asks for it.

### Step 50: Old audit months in object storage (2026-12-26) — DONE

- `docker-compose.archive.yml`, `AuditArchiveJob`, `V30` `audit.audit_archives`. A month older than 12 months becomes one compressed file with object lock; its partition is dropped only after the file was read back and checked. The hash chain steps over the gap with a signed entry. Two admin endpoints list and read the months.
- The storage is Versity Gateway and not MinIO: the community images of MinIO can no longer be pulled. The code uses only the S3 API.
- Tried on the running stack with 40,000 old rows: 32 MB before, 13 MB after, file 3.3 MB, chain intact; storage stopped: the endpoint answers `503`.
- Found by running it with two backends: both did the job at the same time, and the second one logged an error each time. Now it notices that the month is gone.
- `ledger_entries` is not archived; `docs/operations.md` says why and lists the other limits.

### Step 51: Sign in with a passkey (2026-12-26) — DONE

- `V31` `identity.passkeys` (public keys only) and `identity.passkey_challenges` (each used once, five minutes). `PasskeyVerifier` checks the answer with WebAuthn4J: signature, challenge, address of the page, domain, counter, and that the device verified its user.
- A passkey replaces password and 2FA code, because the unlocked device is the second factor. It also works while the account is locked after wrong passwords. Adding one needs the password and sends a real email; removing one needs only the session.
- Passkeys belong to the domain of `PUBLIC_URL`. A new domain means new passkeys for everybody.
- Not done: passkeys in the autofill of the email field, checking the maker of the device, and passkeys for step-up when sending money (that still asks for a code). A new password does not remove passkeys.
- Tests: a software device for the attacks (another site, replay, copied key, another key, unverified user), and Chrome with a virtual device for the page.

### Step 52: Helm chart and releases through Git (2026-12-26) — DONE

- The manifests of `infra/k8s` moved to a Helm chart, `infra/helm/wallet`. `scripts/k8s.ps1` installs it directly; `scripts/gitops.ps1` leaves that to Argo CD, which follows a deployment repository on a small Git server in the cluster.
- Tried under load: changes by hand were undone after 2 seconds; a release and its `git revert` took about 70 seconds each, with 9,678 transfers and none lost; a release with a missing image never replaced the running pods.
- Mailpit runs in the cluster as well, for the links in emails.
- Not in Git: the secrets, and `backend-extra` (settings for trials). Argo CD runs without its own backup and with the default admin user.

### Step 53: Canary releases of the backend (2026-12-26) — DONE

- Argo Rollouts, Traefik and a small Prometheus in the local cluster (`infra/helm/wallet/templates/canary.yaml`, off by default, on with `scripts/gitops.ps1`): 10%, 50%, 100%, with an automatic way back when the new version is worse than the old one. Results in `docs/operations.md`.
- Found on the way: behind nginx, the backend took nginx's address for that of every user, so all users shared the limits per IP (10 sign-ins a minute for the whole site with Docker Compose). nginx now passes on the real address, and the backend believes it.
- Not tried: a version that is ready but slow. The slow ones never became ready. The measurement itself did react once, to a JVM that had just started, and now begins 30 seconds later.

### Step 54: Transfers to another bank (2026-12-26) — DONE

- New module `interbank` (`V32`, `V33`): a saga with a refund. The money returns only after the other bank confirmed that it will not pay. Hourly comparison of both lists, three alerts, a panel on the transfer page, and a simulator in Docker Compose (`infra/other-bank`).
- Tried with two backends: the other bank down for 15 s, each backend killed once, every order sent twice. 480 transfers, none lost or doubled, and both lists agreed. The comparison found a payment of a wrong amount.
- Also checked live: behind nginx, one address over its limit no longer affects another, and an invented `X-Forwarded-For` does not help.
- Not done: these transfers create no outbox event, so the risk rules do not see them; off in Kubernetes. Rules for the rollout are in `docs/operations.md`.
- Checks on the final code: 408 backend tests, 22 of the notification service, 267 of the frontend, 23 browser tests, mutation score 89%, SonarQube gate passed, ZAP without failures, Trivy clean.
- The concept guides quote the current code again (916 excerpts compared), with seven new ones in both languages (223–229). The database diagram has the five new tables.

### Fixes from the readability review (2026-12-31) — DONE

- A sender whose name contains a line break could not send money: the outbox JSON was invalid and the transfer rolled back. `TransferUseCase` now uses `JsonText.escape`.
- Reverse in the admin transactions table opens its form (`AdminReversalFormComponent`) under that row. Before, it only appeared if the audit log happened to show the same transfer. The table reloads after a reversal.
- Replaying a webhook keeps the recorded reason. A replay still never moves money, because only handled deliveries are recorded.
- Card top-ups check the idempotency key before the wallet status. A payment that arrives for a frozen wallet now writes `CARD_TOPUP_FAILED` and a delivery record.
- Checks: 412 backend tests, 268 frontend tests, lint, format, API check and build. Browser tests were not run. On this PC the backend tests need `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:/tmp/jdkuds`.
- Still open from the review: split `TransferUseCase.execute`; statuses as enums.

### `CardTopupUseCase` split into five use cases (2026-12-31) — DONE

- `StartCardTopupUseCase`, `GetCardTopupUseCase`, `VerifyCardTopupUseCase`, `SettleCardTopupUseCase` and `ManageSavedCardsUseCase`. `WebhookDeliveryService` serves the back office. `MockPaymentGateway` signs the events for verify and retry.
- `SettleCardTopupUseCase` is the only place that credits a card top-up. Lock order (intent, then wallet), transactions and the API are unchanged; `docs/openapi.json` is the same.
- New tests hold the old behaviour: five wrong codes, an expired code, one key for two amounts. `SettleCardTopupUseCase` has unit tests and is in the PIT list.
- Checks: 428 backend tests (run in three parallel parts), Spotless, Checkstyle, packaging, mutation score 91%. The frontend did not change. Browser tests and Sonar were not run.

### `AdminComponent` split into sections (2026-12-31) — DONE

- Six section components in `features/admin` keep their own state: wallets, transactions, audit log, risk alerts, webhooks, reconciliation. `AdminComponent` only lays out the page and says which sections an action refreshes. The `ui/` components did not change.
- `PagedList` replaces five copies of the page loading code. `ReversalState` holds the one reversal form that the transactions and the audit log share, with its idempotency key.
- One change for the admin: while an action is saving, only the buttons of its section are disabled, not those of the whole page. A reversal still disables both reversal lists.
- Checks: 283 frontend tests, lint, format, API check and build. The backend did not change. Browser tests were not run.

### Transfer, dashboard and history pages split (2026-12-31) — DONE

- Transfer: `TransferOtpState` holds the one-time code, its window and its email; `ui/transfer-form` is the first step. `TransferComponent` keeps the payment itself and its idempotency key.
- Dashboard: `InstantTopupComponent` (form, retry key), `ui/transfer-activity-chart`, `ui/recent-transactions`. History: `ui/transaction-table`. Both use `transactionTypeLabel`; `saveFile` replaces two copies of the download code.
- The audit log filter offers all 40 actions that the backend writes (`features/admin/domain/audit-actions.ts`). A new action in the backend must be added there.
- NgRx DevTools are no longer in the production bundle: initial total 512 kB -> 499 kB, just under the 500 kB budget. The history store must stay in `app.config.ts`: registered later, it would miss `userChanged` and drop its rows.
- New specs for `CardTopupComponent` and `DashboardComponent`, more cases for transfer and history.
- Checks: 313 frontend tests, lint, format, API check, build, 23 browser tests on the Docker stack with the admin page included. The backend did not change.
- Open: a failed removal of a saved card shows no message unless the global error layer reports it. The cards on the admin page, and the last two on the transfer page, touch each other (`space-y` has no effect on inline host elements).
