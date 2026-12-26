# Digital Wallet (Full Stack Monorepo)

**English** · [ภาษาไทย](README.th.md) · [Languages](README.md)

Portfolio full-stack project with simulated THB money, built to demonstrate **money correctness under concurrency**, Clean Architecture with ArchUnit enforcement, hand-written SQL via Spring `JdbcClient`, PostgreSQL 18, Transactional Outbox + Apache Kafka (KRaft), and an Angular 22 Signals UI styled with Tailwind CSS v4.

[Quick start](#quick-start-local-development-with-demo-data) · [Architecture](#architecture) · [Money correctness](#concurrency--money-correctness-guarantees) · [API](#rest--sse-api-summary) · [Tests](#verification--testing)

---

## How the wallet works

[Follow a 70 THB payment](docs/en/concepts.md) from confirmation to receipt, start with [how a customer signs in](docs/en/concepts/passwords.md), explore [Spring Boot](#spring-boot-backend), [Angular](#angular-frontend), [Kafka](#kafka-and-event-driven-architecture), [Redis](#redis-and-caching), [observability](#observability) or [infrastructure](#database-and-infrastructure), or review [testing and CI](#testing-and-continuous-integration). Each of the 229 guides answers one question with a diagram, two excerpts from this repository and a check you can try.

| Area | Concept guides |
| --- | --- |
| Identity and access | [Password hashing with BCrypt](docs/en/concepts/passwords.md) · [Account lockout](docs/en/concepts/account-lockout.md) · [Multi-factor login](docs/en/concepts/mfa.md) · [TOTP and recovery codes](docs/en/concepts/totp.md) · [JWT access tokens](docs/en/concepts/jwt.md) · [JWKS and signing key rotation](docs/en/concepts/jwks.md) · [Role-based access control](docs/en/concepts/rbac.md) · [Transfer OTP and payment approval](docs/en/concepts/transfer-otp.md) · [Password reset and email links](docs/en/concepts/email-links.md) · [Passkeys (WebAuthn)](docs/en/concepts/passkeys.md) |
| Browser sessions | [Refresh token rotation](docs/en/concepts/refresh-tokens.md) · [Refresh token reuse detection](docs/en/concepts/refresh-reuse.md) · [HttpOnly cookies and CSRF](docs/en/concepts/csrf.md) · [Angular authentication interceptor](docs/en/concepts/auth-interceptor.md) · [Sharing refresh requests across tabs](docs/en/concepts/refresh-coordination.md) · [Idle sessions and signed-in devices](docs/en/concepts/server-sessions.md) |
| API resilience | [Rate limiting and HTTP 429](docs/en/concepts/rate-limiting.md) · [Token bucket and distributed limits](docs/en/concepts/token-bucket.md) · [Redis circuit breaker and fallback](docs/en/concepts/circuit-breaker.md) · [HTTP timeouts and retry backoff](docs/en/concepts/http-retries.md) · [Problem Details and request IDs](docs/en/concepts/problem-details.md) · [Kafka retries and dead-letter topics](docs/en/concepts/dead-letter.md) |
| Caching | [Caching closed-month summaries](docs/en/concepts/caching.md) · [Cache refresh, eviction and expiry](docs/en/concepts/cache-invalidation.md) · [Cache failures and database fallback](docs/en/concepts/cache-fallback.md) |
| Data protection and integrity | [Encrypted personal data and lookup indexes](docs/en/concepts/personal-data.md) · [Audit trail verification](docs/en/concepts/audit-chain.md) · [Ledger reconciliation and snapshots](docs/en/concepts/reconciliation.md) · [Old audit months in object storage](docs/en/concepts/cold-storage.md) |
| Payment policies and automation | [Daily transfer limits](docs/en/concepts/daily-limits.md) · [Post-transfer risk alerts](docs/en/concepts/risk-alerts.md) · [Scheduled payments and worker coordination](docs/en/concepts/scheduled-transfers.md) · [Saga: a transfer to another bank](docs/en/concepts/saga.md) |
| Architecture | [Clean Architecture](docs/en/concepts/clean-architecture.md) · [Dependency injection](docs/en/concepts/dependency-injection.md) · [Modular monolith](docs/en/concepts/modular-monolith.md) |
| Angular | [Angular Signals](docs/en/concepts/signals.md) · [Computed Signals](docs/en/concepts/computed.md) · [NgRx Store and reducers](docs/en/concepts/ngrx-store.md) · [NgRx Effects and RxJS](docs/en/concepts/ngrx-effects.md) · [NgRx Entity](docs/en/concepts/ngrx-entity.md) · [OnPush rendering](docs/en/concepts/onpush.md) · [List rendering and stable IDs](docs/en/concepts/list-tracking.md) |
| Payments and PostgreSQL | [Decimal money and PostgreSQL constraints](docs/en/concepts/money.md) · [Database transactions](docs/en/concepts/transactions.md) · [Paired ledger entries](docs/en/concepts/double-entry.md) · [Concurrency and race conditions](docs/en/concepts/concurrency.md) · [Pessimistic row locking](docs/en/concepts/row-locks.md) · [Deadlock prevention](docs/en/concepts/deadlocks.md) · [Idempotency and safe retries](docs/en/concepts/idempotency.md) · [N+1 queries and batch loading](docs/en/concepts/n-plus-one.md) · [Cursor pagination](docs/en/concepts/cursor-pagination.md) |
| Infrastructure and delivery | [Docker Compose networking](docs/en/concepts/docker-compose.md) · [Transactional outbox](docs/en/concepts/outbox.md) · [Kafka events and consumer groups](docs/en/concepts/kafka.md) · [Consumer deduplication](docs/en/concepts/deduplication.md) · [Redis Pub/Sub](docs/en/concepts/redis.md) · [Server-Sent Events](docs/en/concepts/sse.md) |
| Observability | [All 23 guides](#observability) · [Investigate a delay](docs/en/concepts.md#finding-a-delay) · [Alert runbook](docs/observability/runbook.md) |

For local monitoring, see [P0 setup and log queries](docs/observability/p0.md) and [P1 trace links and dependency monitoring](docs/observability/p1.md).

---

## Redis and caching

[What happens when Redis goes down?](docs/en/concepts.md#redis-and-caching) A monthly report can still load from the ledger, request budgets become local to each process and a live notification can miss a browser on another instance. The inbox remains in PostgreSQL.

| Area | Concept guides |
| --- | --- |
| Configuration and keys | [Redis in the two services](docs/en/concepts/redis-roles.md) · [Redis keys and wallet isolation](docs/en/concepts/redis-keys.md) |
| Report reads | [Closed-month summaries](docs/en/concepts/caching.md) · [Cache-aside reads](docs/en/concepts/cache-aside.md) · [Time to live and expiration](docs/en/concepts/cache-ttl.md) · [Cache stampede risk](docs/en/concepts/cache-stampede.md) |
| Report updates and recovery | [Cache invalidation and refresh](docs/en/concepts/cache-invalidation.md) · [Bulk eviction after a restore](docs/en/concepts/cache-eviction.md) · [Cached object compatibility](docs/en/concepts/cache-serialization.md) · [Database fallback](docs/en/concepts/cache-fallback.md) |
| Shared request budgets | [Rate limiting and HTTP 429](docs/en/concepts/rate-limiting.md) · [Token buckets](docs/en/concepts/token-bucket.md) · [Distributed request budgets](docs/en/concepts/distributed-rate-limiting.md) · [Atomic Lua scripts and bucket expiry](docs/en/concepts/redis-lua.md) |
| Limiter failures | [Redis circuit breaker](docs/en/concepts/circuit-breaker.md) · [Per-instance fallback during a Redis outage](docs/en/concepts/rate-limit-fallback.md) · [Notification request limits](docs/en/concepts/notification-limits.md) |
| Live updates and monitoring | [Redis Pub/Sub](docs/en/concepts/redis.md) · [After-commit broadcasting and duplicate suppression](docs/en/concepts/pubsub-delivery.md) · [Pub/Sub reconnects and missed updates](docs/en/concepts/pubsub-recovery.md) · [Redis memory pressure and eviction](docs/en/concepts/redis-monitoring.md) |

---

## Kafka and event-driven architecture

[Follow a payment from the ledger to the recipient’s inbox](docs/en/concepts.md#after-the-payment). The default publisher sends pending rows from the application. The optional [CDC overlay](docker-compose.cdc.yml) uses Debezium to read committed inserts from PostgreSQL. Both paths keep the transfer and its outbox event in one database transaction.

| Area | Concept guides |
| --- | --- |
| Events and contracts | [Event-driven architecture](docs/en/concepts/event-driven-architecture.md) · [Kafka basics](docs/en/concepts/kafka.md) · [Kafka consumer groups](docs/en/concepts/kafka-consumer-groups.md) · [Record keys, event IDs and offsets](docs/en/concepts/kafka-event-identity.md) · [Event schema evolution](docs/en/concepts/event-schema-evolution.md) · [Contract tests](docs/en/concepts/event-contracts.md) |
| Ordering and delivery | [Partitions and keys](docs/en/concepts/kafka-partitions.md) · [Event ordering across topics](docs/en/concepts/event-ordering.md) · [At-least-once delivery and partial failures](docs/en/concepts/at-least-once.md) · [Consumer deduplication](docs/en/concepts/deduplication.md) · [Eventual consistency and reporting](docs/en/concepts/eventual-consistency.md) |
| Transactional outbox | [Transactional outbox](docs/en/concepts/outbox.md) · [After-commit callbacks](docs/en/concepts/transaction-callbacks.md) · [Publisher coordination](docs/en/concepts/publisher-coordination.md) · [Event retention](docs/en/concepts/event-retention.md) · [Trace propagation](docs/en/concepts/trace-propagation.md) |
| Change data capture | [Change data capture with Debezium](docs/en/concepts/change-data-capture.md) · [Outbox publication filters](docs/en/concepts/outbox-routing.md) · [Logical replication slots and WAL lag](docs/en/concepts/replication-slots.md) · [Kafka Connect and source offsets](docs/en/concepts/kafka-connect.md) · [Debezium outbox event routing](docs/en/concepts/debezium-event-router.md) |
| Failures and recovery | [Listener retries and fixed backoff](docs/en/concepts/kafka-retries.md) · [Failure handling overview](docs/en/concepts/dead-letter.md) · [Dead-letter topics and isolation](docs/en/concepts/dead-letter-topics.md) · [Dead-letter inspection and replay](docs/en/concepts/dead-letter-replay.md) |
| Kafka operations | [Brokers and KRaft](docs/en/concepts/kafka-kraft.md) · [Replication](docs/en/concepts/kafka-replication.md) · [Offsets and reassignment](docs/en/concepts/kafka-offsets.md) · [Kafka consumer lag](docs/en/concepts/consumer-lag.md) |

---

## Observability

[Investigate a delayed transfer notification](docs/en/concepts.md#finding-a-delay) using metrics, logs and traces. For a firing alert, start with the [runbook](docs/observability/runbook.md). For a pattern affecting many customers, compare the [service level objectives](docs/observability/slo.md).

| Area | Concept guides |
| --- | --- |
| Metrics and dashboards | [Prometheus metrics](docs/en/concepts/prometheus.md) · [Grafana dashboards and Explore](docs/en/concepts/grafana.md) · [Micrometer counters and summaries](docs/en/concepts/micrometer.md) · [Gauges and freshness](docs/en/concepts/metric-gauges.md) · [Prometheus target discovery](docs/en/concepts/prometheus-discovery.md) · [Infrastructure exporters](docs/en/concepts/prometheus-exporters.md) · [HTTP histograms and p95 latency](docs/en/concepts/http-histograms.md) |
| Logs and correlation | [Grafana Alloy log collection](docs/en/concepts/alloy.md) · [Loki and request logs](docs/en/concepts/loki.md) · [Structured logging with ECS](docs/en/concepts/structured-logging.md) · [LogQL and label selection](docs/en/concepts/logql.md) · [Log filtering and retention](docs/en/concepts/log-retention.md) |
| Distributed tracing | [Jaeger and distributed tracing](docs/en/concepts/jaeger.md) · [Request IDs and trace IDs](docs/en/concepts/trace-correlation.md) · [Trace sampling and OTLP export](docs/en/concepts/trace-export.md) · [Distributed tracing across the outbox and Kafka](docs/en/concepts/trace-propagation.md) |
| Service levels and alerts | [Alert rules and Alertmanager](docs/en/concepts/alertmanager.md) · [PromQL and recording rules](docs/en/concepts/prometheus-recording-rules.md) · [Transfer service level objectives](docs/en/concepts/transfer-slos.md) · [Error budgets and remaining allowance](docs/en/concepts/error-budgets.md) · [Multi-window burn rate alerts](docs/en/concepts/burn-rate.md) · [Alert inhibition and notification routing](docs/en/concepts/alert-inhibition.md) · [Alert runbooks and coverage checks](docs/en/concepts/alert-runbooks.md) |

---

## Spring Boot backend

[Follow a transfer through Spring](docs/en/concepts.md#spring-boot-backend) to see where the wallet can reject a request, when balances change together and how the publisher learns about a committed payment.

| Area | Concept guides |
| --- | --- |
| Startup and wiring | [Spring Boot startup and component scanning](docs/en/concepts/spring-boot.md) · [Spring constructor injection](docs/en/concepts/spring-dependency-injection.md) · [Bean factories and configuration](docs/en/concepts/spring-beans.md) · [Bean lifecycle and shutdown](docs/en/concepts/bean-lifecycle.md) · [Typed configuration properties](docs/en/concepts/spring-properties.md) · [Conditional beans](docs/en/concepts/conditional-beans.md) · [Profiles and startup runners](docs/en/concepts/spring-profiles.md) |
| Requests and errors | [Servlet filters and request context](docs/en/concepts/servlet-filters.md) · [Security filter ordering](docs/en/concepts/security-filter-chain.md) · [Spring MVC request mapping](docs/en/concepts/spring-mvc.md) · [Jakarta Bean Validation](docs/en/concepts/bean-validation.md) · [Controller advice and exception handling](docs/en/concepts/exception-handling.md) |
| Method calls and transactions | [Aspect-oriented programming with Spring AOP](docs/en/concepts/spring-aop.md) · [Spring proxies and self-invocation](docs/en/concepts/spring-proxies.md) · [Transaction propagation](docs/en/concepts/transaction-propagation.md) · [Rollback rules and failed logins](docs/en/concepts/transaction-rollback.md) |
| Background work | [Transaction completion callbacks](docs/en/concepts/transaction-callbacks.md) · [Scheduled polling and worker coordination](docs/en/concepts/spring-scheduling.md) |

---

## Angular frontend

Trace a visit to [History on a phone](docs/en/concepts.md#angular-frontend), or follow a transfer from the form to the HTTP request. For shared state and rendering, see [list tracking](docs/en/concepts/list-tracking.md) and [OnPush](docs/en/concepts/onpush.md).

| Area | Concept guides |
| --- | --- |
| Angular startup and routing | [Standalone components and bootstrap](docs/en/concepts/angular-bootstrap.md) · [Nested routes and router outlets](docs/en/concepts/angular-routing.md) · [Lazy routes and dynamic imports](docs/en/concepts/lazy-loading.md) · [Functional route guards](docs/en/concepts/route-guards.md) · [Route parameters as component inputs](docs/en/concepts/route-inputs.md) · [Route-scoped dependency injection](docs/en/concepts/route-providers.md) · [Component lifecycle and cleanup](docs/en/concepts/lifecycle.md) |
| Forms and component communication | [Reactive Forms and typed controls](docs/en/concepts/reactive-forms.md) · [Validation and submission state](docs/en/concepts/form-validation.md) · [Form changes and silent restoration](docs/en/concepts/form-events.md) · [In-memory transfer drafts](docs/en/concepts/transfer-draft.md) · [Signal inputs, outputs and two-way binding](docs/en/concepts/component-bindings.md) · [Structural directives and effects](docs/en/concepts/role-directive.md) |
| Angular HTTP data access | [HttpClient query parameters](docs/en/concepts/http-client.md) · [Sharing HTTP results with shareReplay](docs/en/concepts/observable-sharing.md) |
| HTTP and error handling | [HttpClient interceptor order](docs/en/concepts/http-interceptors.md) · [HTTP error reporting and connectivity](docs/en/concepts/http-errors.md) · [Mapping HTTP failures with Either](docs/en/concepts/either.md) · [Authenticated SSE in the browser](docs/en/concepts/angular-stream-client.md) · [Lazy chunk failures and global errors](docs/en/concepts/chunk-recovery.md) |
| RxJS and reactive state | [RxJS Observables and recipient search](docs/en/concepts/rxjs.md) · [Converting Observables to Signals](docs/en/concepts/rxjs-interop.md) · [Subscription cleanup with takeUntilDestroyed](docs/en/concepts/subscription-cleanup.md) · [Bounded polling with RxJS](docs/en/concepts/rxjs-polling.md) · [RxJS marble tests and virtual time](docs/en/concepts/marble-tests.md) · [NgRx DevTools and state masking](docs/en/concepts/ngrx-devtools.md) |
| Localization and presentation | [Angular i18n and localized builds](docs/en/concepts/angular-i18n.md) · [Translation extraction and XLIFF checks](docs/en/concepts/translation-workflow.md) · [Language selection and URL handling](docs/en/concepts/language-switching.md) · [Custom pipes and THB formatting](docs/en/concepts/currency-pipe.md) |
| Responsive design and accessibility | [Responsive navigation with Tailwind](docs/en/concepts/responsive-layout.md) · [Responsive tables and transaction cards](docs/en/concepts/responsive-history.md) · [Template control flow and loading states](docs/en/concepts/template-control-flow.md) · [Accessible autocomplete and keyboard input](docs/en/concepts/combobox.md) |

---

## Database and infrastructure

[Choose a local setup](docs/en/concepts.md#choosing-a-local-setup) or [compare recovery options](docs/en/concepts.md#recovery-choices). The default stack has two PostgreSQL databases and one Kafka broker. Three-broker operation and wallet WAL archiving use optional Compose files.

| Area | Concept guides |
| --- | --- |
| Schema and migrations | [Flyway versioned migrations](docs/en/concepts/flyway.md) · [Java data migrations](docs/en/concepts/java-migrations.md) · [PostgreSQL schemas by module](docs/en/concepts/schema-ownership.md) · [Separate notification database](docs/en/concepts/database-per-service.md) · [Schema compatibility during upgrades](docs/en/concepts/migration-compatibility.md) |
| PostgreSQL queries and connections | [Primary keys, foreign keys and constraints](docs/en/concepts/relational-constraints.md) · [Composite indexes for transaction history](docs/en/concepts/indexing.md) · [Partial indexes and pending work](docs/en/concepts/partial-indexes.md) · [JdbcClient and bound SQL parameters](docs/en/concepts/jdbc.md) · [JSONB and relational event metadata](docs/en/concepts/jsonb.md) · [PostgreSQL upserts for daily summaries](docs/en/concepts/upserts.md) · [HikariCP connection pooling](docs/en/concepts/connection-pooling.md) · [Database timeouts and retryable failures](docs/en/concepts/database-timeouts.md) |
| Docker and runtime operations | [Docker multi-stage builds](docs/en/concepts/docker-images.md) · [Compose profiles and overlays](docs/en/concepts/compose-profiles.md) · [Docker volumes and database isolation](docs/en/concepts/docker-volumes.md) · [Startup, readiness and liveness](docs/en/concepts/health-checks.md) · [Rolling updates and graceful shutdown](docs/en/concepts/rolling-updates.md) · [GitOps with Argo CD](docs/en/concepts/gitops.md) · [Canary releases](docs/en/concepts/canary-release.md) |
| nginx and browser delivery | [nginx reverse proxy](docs/en/concepts/nginx-proxy.md) · [Service discovery and load balancing](docs/en/concepts/nginx-balancing.md) · [Proxying Server-Sent Events](docs/en/concepts/nginx-streaming.md) · [SPA fallback and browser caching](docs/en/concepts/spa-routing.md) |
| Kafka operations | [Kafka brokers and KRaft controllers](docs/en/concepts/kafka-kraft.md) · [Kafka partitions, keys and ordering](docs/en/concepts/kafka-partitions.md) · [Kafka replication and in-sync replicas](docs/en/concepts/kafka-replication.md) · [Consumer offsets and reassignment](docs/en/concepts/kafka-offsets.md) · [Outbox publisher coordination](docs/en/concepts/publisher-coordination.md) · [Event retention and bounded cleanup](docs/en/concepts/event-retention.md) |
| Backup and recovery | [Logical backups with pg_dump](docs/en/concepts/logical-backups.md) · [Scratch restores and consistency checks](docs/en/concepts/restore-validation.md) · [Write-ahead logs and archiving](docs/en/concepts/wal-archiving.md) · [Physical base backups and retention](docs/en/concepts/base-backups.md) · [Point-in-time recovery](docs/en/concepts/pitr.md) |

[Database diagram](docs/architecture/postgresql-erd.svg) · [Infrastructure diagram](docs/architecture/infrastructure.svg) · [Backup commands](#backup-and-restore) · [Operations](#operations)

---

## Testing and continuous integration

[Find the workflow for a change](docs/en/concepts.md#which-workflow-should-i-look-for) or follow a payment through the checks below. GitHub Actions builds and tests the wallet in temporary environments. The repository has no workflow that deploys to staging or production.

| Area | Concept guides |
| --- | --- |
| Java testing | [JUnit and boundary tests](docs/en/concepts/junit.md) · [Mockito and repository doubles](docs/en/concepts/mockito.md) · [Testcontainers and Spring service connections](docs/en/concepts/testcontainers.md) · [Spring Boot and MockMvc integration tests](docs/en/concepts/mockmvc.md) · [Coordinated concurrency tests](docs/en/concepts/concurrency-tests.md) · [Failure injection and recovery](docs/en/concepts/chaos-testing.md) · [Backup and restore drills](docs/en/concepts/restore-tests.md) |
| Architecture and contracts | [ArchUnit dependency rules](docs/en/concepts/archunit.md) · [SQL table ownership tests](docs/en/concepts/table-ownership.md) · [Angular architecture lint rules](docs/en/concepts/eslint-boundaries.md) · [OpenAPI snapshots and TypeScript contracts](docs/en/concepts/openapi-tests.md) · [Kafka event contract tests](docs/en/concepts/event-contracts.md) |
| Browser and performance testing | [Angular TestBed and Vitest](docs/en/concepts/vitest.md) · [Playwright browser tests](docs/en/concepts/playwright.md) · [Automated accessibility checks with axe](docs/en/concepts/accessibility-tests.md) · [k6 load testing](docs/en/concepts/k6.md) |
| Quality and coverage | [Formatting and static checks](docs/en/concepts/style-checks.md) · [JaCoCo and LCOV coverage](docs/en/concepts/coverage.md) · [PIT mutation testing](docs/en/concepts/mutation-testing.md) · [SonarQube Cloud and quality gates](docs/en/concepts/sonarqube.md) · [Angular production build budgets](docs/en/concepts/bundle-budgets.md) |
| Continuous integration | [GitHub Actions and path filters](docs/en/concepts/github-actions.md) · [Build jobs and dependency caches](docs/en/concepts/ci-builds.md) · [CI reports and failure artifacts](docs/en/concepts/ci-artifacts.md) · [Temporary environments and delivery scope](docs/en/concepts/ci-delivery.md) · [Local verification with PowerShell](docs/en/concepts/local-verification.md) · [Testing workflows and alert rules](docs/en/concepts/monitoring-tests.md) |
| Security checks | [Dependabot and npm audit](docs/en/concepts/dependency-updates.md) · [Trivy repository and image scanning](docs/en/concepts/trivy.md) · [OWASP Dependency-Check](docs/en/concepts/dependency-check.md) · [OWASP ZAP baseline and runtime checks](docs/en/concepts/zap-baseline.md) |

[Run the checks locally](#verification--testing) · [Compare the six workflows](docs/en/concepts.md#which-workflow-should-i-look-for)

---

## Tech Stack
- **Backend (`backend/`)**: Java 21, Maven Wrapper (`mvnw`), Spring Boot `4.2.0`, Spring `JdbcClient` (no JPA), PostgreSQL 18 (`uuidv7()`, `TIMESTAMPTZ`, `NUMERIC(19,2)`, `JSONB`), Flyway (`V1`–`V33`, including [Java migration V19](docs/en/concepts/java-migrations.md)), Spring Security (stateless JWT + rotated SHA-256 hashed refresh tokens with reuse detection, `USER`/`ADMIN` role isolation, in-memory or Redis rate limiting), Jakarta Validation, Spring for Apache Kafka, Micrometer + Prometheus, springdoc-openapi Swagger UI (`dev` profile only).
- **Notification service (`notification-service/`)**: a second Spring Boot application on the same stack. Inbox, live SSE and mock mailbox, fed only by Kafka events.
- **Frontend (`frontend/`)**: Angular `22.3` (standalone components + Signals + NgRx Store, Effects and Entity), Tailwind CSS v4 (Light Fintech Sapphire -> Ocean Teal theme), responsive layout (desktop header navigation + mobile bottom navigation), `proxy.conf.json`, Vitest, Playwright E2E, `angular-eslint`, Prettier.
- **Infrastructure & Quality**: Docker Compose (`postgres:18-alpine` + `apache/kafka:3.9.0` KRaft mode, optional `app` profile with backend + nginx frontend images), Testcontainers, ArchUnit, Spotless (`palantirJavaFormat`), Checkstyle, JaCoCo, PIT mutation testing, OpenAPI contract snapshot (`docs/openapi.json`) + generated TypeScript types, axe-core accessibility gate, Prometheus alert rules, k6 load test, GitHub Actions CI (path-filtered `backend/`, `frontend/`, SonarQube Cloud), Dependabot.

---

## Repository Layout
```text
digital-wallet/
├── backend/src/main/java/com/example/wallet/
│   ├── shared/          # module: outbox, events, metrics and common types
│   ├── audit/           # module: audit log and hash chain
│   ├── ledger/          # module: wallets, balances, ledger entries, history, reconciliation
│   ├── identity/        # module: users, login, tokens, 2FA and step-up
│   ├── notification/    # module: asks the notification service to deliver messages
│   ├── recipient/       # module: recipient lookup, saved recipients, aliases, banks
│   ├── transfer/        # module: transfers, OTP, reversals, receipts, daily limit, favorites
│   ├── interbank/       # module: transfers to another bank (saga, refund, comparison)
│   ├── payment/         # module: top-ups, saved cards and payment webhooks
│   ├── risk/            # module: fraud and velocity alerts
│   ├── scheduling/      # module: one-time and recurring transfers
│   ├── reporting/       # module: summaries and monthly statements
│   ├── admin/           # module: admin console API and cross-module queries
│   │                    # modules use the same layers: domain/, application/, adapter/
│   │                    # other modules may use only a module's api/
│   └── config/          # wires the modules: security rules, error responses, rate limiting, cache, OpenAPI, DevDataSeeder
├── frontend/src/app/
│   ├── core/            # API clients, session, guards, interceptors, wallet state
│   ├── domain/          # entities, repository contracts, use cases, shared types
│   ├── data/            # repository implementations and DTO mappers
│   ├── layout/          # application shell
│   ├── shared/          # reusable UI and helpers
│   ├── features/        # account, admin, auth, dashboard, history, mailbox, receipt, transfer
│   └── injection*.ts    # domain providers for the app and lazy admin area
├── frontend/e2e/        # Playwright full-stack E2E + axe accessibility tests
├── docs/openapi.json    # reviewed API contract snapshot (OpenApiContractSnapshotTest)
├── infra/               # Prometheus and Alertmanager config, alert rules, Grafana dashboards
├── k6/                  # load & concurrency benchmark (+ RESULTS.md)
├── README.en.md / README.th.md
├── docs/en/             # English walkthrough (concepts.md) and guides (concepts/)
├── docs/th/             # คู่มือภาษาไทย (concepts.md) และบทเรียนรายหัวข้อ (concepts/)
├── scripts/verify-all.ps1  # local checks with optional security stages
├── .github/workflows/   # backend-ci, notification-ci, frontend-ci, e2e, security, sonar
├── docker-compose.yml   # plus optional parts: .monitoring, .pitr, .kafka-cluster, .backup, .replica, .cdc
├── AGENTS.md / CLAUDE.md / GEMINI.md
└── PROGRESS.md
```

---

## Architecture

### System overview

![Angular calls the Spring Boot monolith, which uses Redis for rate limits, PostgreSQL for transfers and Kafka for events. Grafana brings together metrics, logs and traces.](docs/architecture/system-overview.svg)

**Follow a payment.** Angular submits a transfer over REST. Spring Boot checks the rate limit in Redis when configured, then commits the balance changes, ledger entries and outbox event together in PostgreSQL. The dashed arrows show what happens after commit. The publisher reads the outbox and sends the event to Kafka. Listeners in the backend update summaries and evaluate risk. The separate notification service stores the notification in its own database and pushes it to connected browsers over SSE.

**Follow a request in Grafana.** Start with a latency spike in Prometheus, find the matching backend logs in Loki and open the linked Jaeger trace. The [Compose observability profile](docker-compose.yml) includes these services and Alloy for log collection. Set `TRACING_EXPORT_ENABLED=true` to export spans. The [monitoring overlay](docker-compose.monitoring.yml) adds PostgreSQL, Kafka and Redis exporters. See the [logging setup](docs/observability/p0.md) and [trace and exporter guide](docs/observability/p1.md).

There are three applications: the Angular SPA, the Spring Boot backend and the [notification service](#notification-service). The backend is a **modular monolith**. One [Maven module](backend/pom.xml) starts from [DigitalWalletBackendApplication](backend/src/main/java/com/example/wallet/DigitalWalletBackendApplication.java). HTTP handlers, Kafka listeners, scheduled tasks and batch jobs share that deployment. Packages separate responsibilities, and PostgreSQL provides the transaction boundary for money movement.

| Question | Start here |
| --- | --- |
| How are Docker Compose services, overlays and observability wired? | [Docker Compose infrastructure](#docker-compose-infrastructure) |
| How do the PostgreSQL tables relate? | [Database ER diagram](#database-er-diagram) |
| Where does a page get its data? | [Angular project structure](#angular-project-structure) |
| What runs inside the backend? | [Spring Boot modular monolith](#spring-boot-modular-monolith) |
| What runs outside it, and why? | [Notification service](#notification-service) |
| How do the two applications implement Clean Architecture? | [Clean Architecture across a transfer](#clean-architecture-across-a-transfer) |
| What happens after commit? | [Runtime dependencies](#runtime-dependencies) and [transfer sequence](#transfer-one-transaction-then-asynchronous-side-effects) |

### Docker Compose infrastructure

[Open the full-size infrastructure diagram](docs/architecture/infrastructure.svg) for the complete container topology across the default stack (`--profile app`), optional overlays (`docker-compose.cdc.yml`, `docker-compose.kafka-cluster.yml`, `docker-compose.replica.yml`, `docker-compose.pitr.yml`, `docker-compose.backup.yml`, `docker-compose.analytics.yml`, `docker-compose.archive.yml`), and the observability stack (`--profile observability` + `docker-compose.monitoring.yml`). Frontend RUM (Core Web Vitals, route views and browser errors) flows through nginx `/telemetry/faro` into Alloy `faro.receiver` → Loki → Grafana, and the optional ClickHouse overlay ingests Kafka transfer events directly for OLAP dashboards in Grafana — with zero duplicate monitoring or BI tools.

[![Docker Compose infrastructure topology covering core services, app profile, CDC, Kafka 3-broker cluster, PostgreSQL replica, PITR, backups and observability](docs/architecture/infrastructure.svg)](docs/architecture/infrastructure.svg)

### Database ER diagram

[Open the full-size PostgreSQL diagram](docs/architecture/postgresql-erd.svg) to inspect all **38 tables and 38 foreign keys across Flyway V1–V33 and the notification service V1 migration**. The diagram marks V24 keyed PII encryption (`[E]`), V25 monthly range partitions on `ledger.ledger_entries` and `audit.audit_logs` (`[P]` with composite `(id, created_at)` primary keys), the V26 `wallet_outbox` CDC publication on `shared.outbox_events`, V27 `session_started_at` on `identity.refresh_tokens`, and the separate [notification database](notification-service/src/main/resources/db/migration/V1__inbox_and_mailbox.sql) (`notification.notifications`, `notification.mock_emails`, `notification.processed_events`).

[![PostgreSQL ER diagram showing user and wallet ownership, transfers, reversals, top-ups, ledger entries, event storage, notification database and Spring Batch metadata](docs/architecture/postgresql-erd.svg)](docs/architecture/postgresql-erd.svg)

Read each arrow from the referenced parent to the child. The label names the child's foreign key. `0..1` means the parent can have at most one matching child, while `0..*` allows many. A trailing `?` means the child can omit that reference. The diagram focuses on keys. Open the SVG directly and hover over a table for its complete column list.

Since `V20`, the backend groups tables into schemas such as `identity.users` and `ledger.wallets`. Flyway and Spring Batch metadata stay in `public`. The notification service has its own database. V23 preserves legacy notification tables if they contain rows or the service has used the schema. See [the migration checks](docs/en/concepts/database-per-service.md).

| Follow this relationship | What PostgreSQL enforces |
| --- | --- |
| `users → wallets` | Each wallet belongs to one user. A unique constraint on `wallets.user_id` limits each user to one wallet. |
| `wallets → transfers` | Both `from_wallet_id` and `to_wallet_id` reference wallets. The two arrows distinguish the sender and recipient. |
| `transfers → transfer_reversals` | A transfer can have at most one reversal. A separate FK identifies the administrator who issued it. |
| `wallets → ledger_entries` | Every entry has an owning wallet. The counterparty is optional. The application interprets `reference_type` and `reference_id` to locate the originating transaction. |
| `topups → card_topup_intents → webhook_deliveries` | An intent may exist before a top-up succeeds. Each webhook delivery must reference an intent. |
| `batch_job_instance → batch_job_execution → batch_step_execution` | Job and step executions have separate context tables. The application records `monthly_statements.job_execution_id` without a database FK. |

**Event storage.** The publisher sends an outbox event ID through Kafka. Consumers deduplicate with the composite primary key `processed_events(consumer_group, event_id)`. PostgreSQL does not require a matching `outbox_events` row, so the diagram shows these tables separately.

### Angular project structure

![Angular source map showing screens, state, domain contracts, provider bindings and HTTP adapters](docs/architecture/angular.svg)

Start at [app.config.ts](frontend/src/app/app.config.ts) for global providers and [app.routes.ts](frontend/src/app/app.routes.ts) for navigation. The [admin route](frontend/src/app/admin.routes.ts) loads [admin providers](frontend/src/app/injection.admin.ts) with the backoffice. The other domain providers live in [injection.ts](frontend/src/app/injection.ts).

| Responsibility | Where to look | Example |
| --- | --- | --- |
| Screen state | [transfer](frontend/src/app/features/transfer) | The container keeps form input, the retry key and the uncertain-outcome flag in Signals. Children in `ui/` receive values and emit actions. |
| Screen rules | [transfer/domain](frontend/src/app/features/transfer/domain) | Pure functions handle screen-specific decisions. The top-level [domain](frontend/src/app/domain) holds reusable business types and contracts. |
| Shared state | [wallet state](frontend/src/app/core/state/wallet) and [history data access](frontend/src/app/features/history/data-access) | NgRx effects handle loading. The history reducer uses NgRx Entity to manage records. A transfer submission goes directly through its facade. |
| Transport | [core/api](frontend/src/app/core/api) and [interceptors](frontend/src/app/core/interceptors) | HTTP services work with DTOs. The app registers error, authentication and resilience interceptors. |
| Mapping | [data/repositories](frontend/src/app/data/repositories) | Repository implementations convert DTOs into entities and expose failures through `Either`. |

The [ESLint boundaries rule](frontend/eslint/architecture-boundaries.js) checks imports. Keep feature code independent of other features and keep Angular imports out of the domain. For the auth exception, test providers and a worked example, see the [frontend architecture guide](docs/frontend-architecture.md).

### Spring Boot modular monolith

![Twelve backend modules in dependency order, each used only through its api package, with config wiring them and one database behind them](docs/architecture/spring-boot.svg)

| Package | Responsibility | Source example |
| --- | --- | --- |
| `adapter.in.web` | Validate the HTTP request and pass the authenticated identity to the use case. | [TransferController](backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java) |
| `application.usecase` | Coordinate business rules and transaction boundaries. Controllers call concrete use cases directly. | [TransferUseCase](backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java) |
| `domain` | Represent business data and errors in plain Java. | [Models](backend/src/main/java/com/example/wallet/transfer/domain/model) and [exceptions](backend/src/main/java/com/example/wallet/transfer/domain/exception) |
| `application.port.out` | Define operations that the application needs from infrastructure. | [WalletRepository](backend/src/main/java/com/example/wallet/ledger/application/port/out/WalletRepository.java) |
| `adapter.out.persistence` | Implement ports using handwritten SQL and Spring `JdbcClient`. | [JdbcWalletRepository](backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java) |
| `adapter.out.messaging` | Publish committed outbox events and clean up published rows. | [OutboxEventPublisher](backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) |
| `adapter.in.kafka` | Process daily summaries and risk alerts in separate consumer groups. | [RiskAlertConsumer](backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java) |
| `adapter.in.scheduling` and `adapter.in.batch` | Run periodic work and generate monthly statements. | [Scheduled jobs](backend/src/main/java/com/example/wallet/scheduling/adapter/in/scheduling) and [MonthlyStatementJobConfig](backend/src/main/java/com/example/wallet/reporting/adapter/in/batch/MonthlyStatementJobConfig.java) |

[ArchitectureTest](backend/src/test/java/com/example/wallet/ArchitectureTest.java) checks that the domain stays independent of Spring and the outer layers, that the application avoids adapter and configuration dependencies, and that domain exceptions are unchecked. [Flyway migrations](backend/src/main/resources/db/migration) record schema evolution, including the audit hash chain in V16, outbox trace context in V17 and batch metadata and monthly statements in V18.

### Clean Architecture across a transfer

![Runtime path from TransferComponent through the Angular repository to HTTP, then through TransferController and Spring ports to PostgreSQL](docs/architecture/clean-architecture.svg)

The arrows show **runtime calls**. To see **source dependencies**, start at the repository contracts. Each use case knows the operations it needs. The implementation imports the contract, so the use case can run without knowing how HTTP or SQL works.

1. [TransferComponent](frontend/src/app/features/transfer/transfer.component.ts) passes the recipient, amount, note and retry key to [TransferFacade](frontend/src/app/features/transfer/data-access/transfer.facade.ts). The facade invokes [SendTransferUseCase](frontend/src/app/domain/usecases/transfer/send-transfer.use-case.ts).
2. Angular resolves the abstract [TransferRepository](frontend/src/app/domain/repositories/transfer.repository.ts) to [TransferRepositoryImpl](frontend/src/app/data/repositories/transfer.repository.impl.ts). It calls [WalletApiService](frontend/src/app/core/api/wallet-api.service.ts). On the way back, the [mapper](frontend/src/app/data/repositories/transfer.repository.mapper.ts) converts the response, and `foldOrThrow()` exposes failures to the component.
3. Spring receives `POST /api/v1/transfers`. The controller takes the sender from the authenticated principal. The use case locks both wallets in ascending UUID order before checking the sender wallet and idempotency key.
4. For a new transfer, the use case checks status, funds, daily limit and applicable OTP policy. It writes both balances, the transfer, two ledger entries, audit data and the outbox event in the same transaction. The publisher can see the event only after commit.

**Example — a timeout after commit.** Alice starts with 1,000.00 THB and Bob with 200.00 THB. Alice sends 125.00 THB. The database commits, but the browser loses the response.

| Next request | Alice (THB) | Bob (THB) | Result |
| --- | ---: | ---: | --- |
| Original transfer commits | 875.00 | 325.00 | One transfer with a matching debit and credit |
| Retry with the same key and normalized payload | 875.00 | 325.00 | Original transfer returned without consuming another OTP |
| Retry with the same key and 150.00 THB | 875.00 | 325.00 | `409 Conflict` because the request hash changed |

A fresh key represents a new payment. Preserve the key while the outcome is unknown. A wrong email code is a separate case. [TransferOtpService](backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferOtpService.java) records the failed attempt before money moves, and `TransferUseCase` allows that attempt to commit on `TransferOtpException`. See [transfer tests](backend/src/test/java/com/example/wallet/TransferIntegrationTest.java) and [OTP tests](backend/src/test/java/com/example/wallet/TransferOtpIntegrationTest.java).

### Runtime dependencies

```mermaid
flowchart LR
    subgraph Client
        UI["Angular 22 SPA<br/>(Signals, Tailwind)"]
    end
    subgraph Backend["Spring Boot 4 backend (modular monolith)"]
        direction TB
        WEB["adapter.in.web<br/>REST controllers"]
        KIN["adapter.in.kafka<br/>consumers"]
        SCH["adapter.in.scheduling<br/>jobs"]
        UC["application.usecase<br/>(@Transactional)"]
        PORT["application.port.out<br/>interfaces"]
        DOM["domain<br/>(plain Java)"]
        JDBC["adapter.out.persistence<br/>JdbcClient + SQL"]
        PUB["adapter.out.messaging<br/>OutboxEventPublisher"]
        WEB --> UC
        KIN --> UC
        SCH --> UC
        UC --> PORT
        UC --> DOM
        JDBC -. implements .-> PORT
    end
    PG[("PostgreSQL 18<br/>wallets, ledger_entries,<br/>outbox_events, ...")]
    K[["Kafka (KRaft)<br/>wallet.transfer.completed<br/>wallet.transfer.reversed<br/>wallet.notification.requested<br/>wallet.email.requested<br/>+ .DLT"]]
    NOTIF["Notification service<br/>inbox, SSE, mock mailbox"]
    R[("Redis<br/>rate-limit buckets")]
    PROM["Prometheus + Grafana<br/>alerts.yml"]
    UI -- "JWT / REST" --> WEB
    UI -- "JWT / REST / SSE" --> NOTIF
    K --> NOTIF
    NOTIF -- "own schema" --> PG
    JDBC --> PG
    PUB -- "poll SKIP LOCKED" --> PG
    PUB -- "publish, then mark published_at" --> K
    K --> KIN
    WEB -. optional .-> R
    PROM -- "/actuator/prometheus" --> Backend
```

A publisher crash after Kafka acknowledges a message but before PostgreSQL records publication can cause redelivery. Each consumer group records the event ID so that replaying an event does not repeat its database work.

### Notification service

[notification-service/](notification-service) was the backend's `notification` module. It is the one part taken out as a service, because money never depends on it: a transfer commits whether or not the recipient can be told about it.

| Question | Answer |
| --- | --- |
| How does the backend reach it? | Only through events. [OutboxNotificationRequests](backend/src/main/java/com/example/wallet/notification/adapter/out/messaging/OutboxNotificationRequests.java) writes a request to the outbox in the caller's transaction and sends it right after the commit. The service asks the backend over HTTP only for the public keys of access tokens. |
| What if it is down? | Transfers go on. Events wait in Kafka and are handled once it is back. Emailed codes wait too, so a new transfer that needs one cannot be confirmed meanwhile. |
| What if an event arrives twice? | [NotificationConsumers](notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) stores each event id in the transaction of its effect and skips the second one. |
| Who owns the data? | The service, in its own PostgreSQL server (`notification-postgres`) with its own Flyway history. Neither side can read the other's tables. |
| Who can read an emailed code on its way? | Only the service: the backend encrypts emails with `MESSAGE_ENCRYPTION_KEY` before they reach the outbox and Kafka. The mock mailbox stores them readable. |
| Can several run? | Yes. `NOTIFICATION_REPLICAS` controls the instance count. Three partitions allow up to three active consumers per topic in a group. Redis Pub/Sub forwards updates between instances. The configured Kafka session timeout is 15 seconds. Actual reassignment and delivery can take longer. |
| How does it know the user? | It checks the access token itself with the public key that the wallet publishes at `/.well-known/jwks.json`. It cannot sign tokens. It keeps the last known keys while the wallet is down and fetches new ones when a token names an unknown key. |
| How does the browser find it? | It does not. Nginx (or the dev proxy) sends `/api/v1/notifications` and `/api/v1/mailbox` there. |
| What keeps both sides in step? | JSON schemas in [docs/events](docs/events), tested by the sender and by the receiver, and [docs/openapi-notification.json](docs/openapi-notification.json) for the frontend. |

**What it costs.** Emails arrive a moment after the request instead of with it, so the frontend asks until they are there ([wait-for-email.ts](frontend/src/app/shared/mock-email/wait-for-email.ts)). Some small classes exist twice (request id, token check, error format). There is a second database to back up, a second set of rate limits, and a key both sides must share. A backup of both databases is not from the same instant, so after a restore the inbox can miss messages or repeat some; money is only in the wallet's database.

### Transfer: one transaction, then asynchronous side effects

[![Money transfer sequence showing the sender's Angular receipt, Spring Boot transaction, PostgreSQL outbox, Kafka delivery and recipient's live notification](docs/architecture/transfer-sequence.svg)](docs/architecture/transfer-sequence.svg)

[Open the full-size sequence diagram](docs/architecture/transfer-sequence.svg). The two Angular lanes represent different users. The notification listener runs in the notification service, the other Spring Boot lanes in the backend. The diagram shows one possible delivery order after commit.

1. **Confirm the payment.** [TransferComponent](frontend/src/app/features/transfer/transfer.component.ts) requests the verification method at `POST /api/v1/transfers/otp`. It submits the confirmed payment to `POST /api/v1/transfers` with the bearer token, `Idempotency-Key` and any required verification data.
2. **Return the sender's receipt.** Once PostgreSQL commits the transfer and outbox row, the API can return `201 Created`. Angular navigates to `/transfer/receipt/:id` using the returned transfer ID. The sender does not wait for Kafka or the recipient's browser.
3. **Publish and consume.** The [outbox publisher](backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) waits for broker acknowledgement before marking the event published. The [notification listener](notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) checks the event ID for its consumer group, skips duplicates and inserts the recipient's notification. It pushes over SSE after its transaction has committed, when the insert produced a new notification.
4. **Notify the recipient.** [NotificationStreamService](frontend/src/app/core/notifications/notification-stream.service.ts) listens for `transfer-received` on the authenticated `GET /api/v1/notifications/stream` connection. The [app shell](frontend/src/app/layout/app-shell.component.ts) shows a toast, the [bell](frontend/src/app/shared/notifications/notification-bell.component.ts) refreshes and an open [dashboard](frontend/src/app/features/dashboard/dashboard.component.ts) reloads wallet data. If the recipient is offline, the saved notification is available in the inbox after the listener transaction commits.

<details>
<summary>Default application publisher with SQL locks and Kafka consumers</summary>

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant T as TransferController
    participant U as TransferUseCase
    participant DB as Wallet PostgreSQL
    participant P as OutboxEventPublisher
    participant K as Kafka
    participant N as Notification service
    participant I as Notification PostgreSQL
    participant R as Summary and risk groups

    C->>T: POST /api/v1/transfers (Idempotency-Key)
    T->>U: execute(sender from JWT, recipient, amount)
    rect rgb(235, 245, 255)
    note over U,DB: single DB transaction
    U->>DB: SELECT ... WHERE id IN (a, b) ORDER BY id FOR NO KEY UPDATE
    U->>DB: idempotency check (from_wallet_id, key, request_hash)
    U->>DB: status, balance, daily limit, transfer OTP checks
    U->>DB: UPDATE wallets x2, INSERT transfers
    U->>DB: INSERT ledger_entries (TRANSFER_OUT debit + TRANSFER_IN credit)
    U->>DB: INSERT audit_logs, INSERT outbox_events
    end
    U-->>C: 201 Created (replay: same body, no new rows)
    loop Poll unpublished events
        P->>DB: SELECT unpublished FOR UPDATE SKIP LOCKED
        P->>K: send (X-Event-Id header)
        P->>DB: UPDATE published_at after broker ack
    end
    K->>N: at-least-once delivery
    N->>I: Deduplicate and store inbox item in one transaction
    Note over N: Live delivery follows inbox commit
    K->>R: Independent delivery to each group
    R->>DB: Each group deduplicates and commits its own work
```

</details>

### Admin reversal: compensate, never rewrite

```mermaid
sequenceDiagram
    autonumber
    participant A as Admin
    participant R as ReverseTransferUseCase
    participant DB as PostgreSQL
    participant K as Kafka (via outbox)

    A->>R: POST /admin/transfers/{id}/reversal (Idempotency-Key, reason)
    rect rgb(255, 243, 235)
    note over R,DB: single DB transaction
    R->>DB: lock transfer + both wallets (ascending id)
    R->>DB: unique transfer_reversals row (409 if already reversed)
    R->>DB: REVERSAL_OUT debit on original recipient, REVERSAL_IN credit on original sender
    R->>DB: transfers.status = REVERSED, audit log, outbox wallet.transfer.reversed + wallet.notification.requested x2
    end
    R-->>A: 201 Created
    K-->>DB: DailySummaryConsumer subtracts the reversed amount (idempotent)
```

Every 15 minutes `LedgerReconciliationJob` re-checks the whole picture in one `REPEATABLE READ` snapshot: each wallet balance equals its ledger net, every transfer and reversal has exactly one balanced debit/credit pair, every top-up has exactly one credit, and the sum of all balances equals the sum of all top-ups.

---

## Concurrency & Money Correctness Guarantees
1. **Clean Architecture**: `adapter -> application -> domain`, enforced automatically by `ArchitectureTest` (ArchUnit). `ModuleArchitectureTest` enforces the boundaries between modules.
2. **Ordered Wallet Locking**: Every transfer locks both wallets inside a single DB transaction using PostgreSQL ascending UUID order (`WHERE id IN (:firstId, :secondId) ORDER BY id ASC FOR NO KEY UPDATE`).
3. **Strict Idempotency**: `POST /api/v1/topups` and `POST /api/v1/transfers` require an `Idempotency-Key` header. Replaying the same key with the same normalized payload returns the original response; reusing the key with a different payload returns `409 Conflict` (`ProblemDetail`).
4. **Transactional Outbox (No Dual Writes)**: Transfers never call `KafkaTemplate.send()` directly. They write `outbox_events` in the payment transaction. By default the application marks `published_at` after broker acknowledgement. [CDC mode](docs/en/concepts/outbox-routing.md) sets it on insert so Debezium takes responsibility for delivery.
5. **At-Least-Once Consumer Deduplication & DLT**: Kafka consumers deduplicate by `(consumer_group, event_id)` in `processed_events`. Retryable listener failures get two retries with `FixedBackOff`. Recovery routes records to the source topic with `.DLT` appended. See [dead-letter replay](docs/en/concepts/dead-letter-replay.md).
6. **Scheduled Transfers Run Exactly Once per Occurrence**: each due schedule is locked with `FOR UPDATE SKIP LOCKED` and executed through the normal transfer path with the idempotency key `sched-<id>-<occurrence epoch>`, in the same transaction that advances `next_run_at`. Parallel workers or a retry after a crash cannot debit twice.
7. **Freeze Serializes with Money Movement**: admin freeze/unfreeze locks the wallet row, so it cannot interleave with an in-flight top-up or transfer.
8. **Refresh Token Reuse Detection**: presenting an already-rotated refresh token revokes every session of that user.
   - The token is in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie for `/api/v1/auth` only, so page scripts cannot read it. `/refresh` and `/logout` also need the `XSRF-TOKEN` cookie's value in the `X-XSRF-TOKEN` header. The access token (15 min) is only in the memory of the page; after a reload the page gets a new one with the cookie. A token rotated less than 10 seconds ago is still accepted once more, because a reload can cancel the answer; reuse after that ends every session of the user.
   - A session ends after 15 minutes without mouse, touch or keyboard (the page asks one minute before), and 12 hours after signing in, however active. The page and the server check both. The server cannot see a person, so the page reports the idle time with every renewal (`X-Idle-Seconds`), and a session it has not heard from for 30 minutes is over whatever the page says.
   - **Account → Signed-in devices** lists the sessions and signs them out. The access token names its session (`sid`), so the backend refuses it at once. The notification service does not ask the backend and accepts it until it expires (at most 15 minutes).
9. **Daily Limit Under the Wallet Lock**: the sum of today's outgoing transfers is checked while the sender wallet is locked, so concurrent transfers cannot both pass against the same remaining budget. Reversed transfers stop counting.
10. **Reversals Never Rewrite History**: an admin reversal adds `REVERSAL_OUT` / `REVERSAL_IN` ledger rows (same ascending lock order as transfers), is unique per transfer, and is idempotent per key. `LedgerReconciliationJob` checks every 15 minutes that each wallet balance equals the net of its ledger and that the system-wide double-entry invariants hold (`wallet_ledger_invariant_violations`, alert `LedgerInvariantViolation`).
11. **Paying by Alias Hides Emails**: transfers to a bank account or PromptPay phone (mock aliases a user links to their wallet) show the sender a masked name and number; history and notifications never reveal the other side's email.
12. **2FA Codes Are Single-Use**: TOTP secrets are stored AES-GCM encrypted; each time step and each recovery code is accepted once. The code for a user-initiated transfer is checked inside the transfer transaction, after the idempotency replay check.
13. **Risk Rules Off the Hot Path**: fraud / velocity rules run in `RiskAlertConsumer` on `wallet.transfer.completed` (deduplicated by event id), so they can never slow down or roll back a transfer. The velocity window is anchored on the transfer time, so consumer lag or a replay gives the same result.
14. **Short-Lived Secrets Expire from the Database**: each module's nightly cleanup job (`TransferOtpCleanupJob`, `MfaChallengeCleanupJob`, and `MockEmailCleanupJob` in the notification service) purges its own rows: expired transfer OTP / login MFA challenges (after a 24 h grace) and mock emails older than 30 days. Kafka keeps email events, which can hold a one-time code, for one day. Rows are deleted in batches with `FOR UPDATE SKIP LOCKED`.

---

## REST & SSE API Summary

All errors return RFC 9457 `ProblemDetail` (`application/problem+json`) with `code` and `requestId`.

### Error handling & resilience
| Situation | Backend answer | Frontend behaviour |
|---|---|---|
| Business rule (balance, limit, frozen, state) | 4xx with a catalogued `code` | Inline message in the form (catalog text or server `detail`) |
| Validation | 400 `VALIDATION_ERROR` + `errors{field: message}`; only explicit `InvalidInputException` text is echoed | Inline message naming the field |
| Unknown path / wrong method / media type / missing param | 404 / 405 (+ `Allow`) / 415 / 400 | — |
| Rate limited, account locked | 429 / 423 + `Retry-After` | Countdown banner / catalogued message |
| DB down or pool exhausted | 503 `SERVICE_UNAVAILABLE` + `Retry-After: 5` | Toast; idempotent calls retried automatically when `Retry-After` ≤ 5 s |
| Lock / statement timeout, deadlock | 503 `DATABASE_BUSY` + `Retry-After: 1` (nothing changed) | Retried automatically (reads and `Idempotency-Key` writes) |
| Unexpected bug | 500 `INTERNAL_ERROR`, generic text, **stack trace logged with `requestId`** | Toast showing the `requestId` to quote |
| Offline / timeout / gateway error | — | Offline banner; GET and `Idempotency-Key` POSTs retried 2× with back-off; a transfer or top-up whose result is unknown offers "Check status", which re-sends the **same** key (never charged twice) |
| Unhandled frontend error / stale lazy chunk after deploy | — | `GlobalErrorHandler` toast; reloads once for a missing chunk |

Every code is listed once in `ApiErrorCode` (a test scans the sources so the list cannot drift), published as the `ProblemDetail.code` enum in [docs/openapi.json](docs/openapi.json) and generated into a TypeScript union the frontend message catalog is typed against.

The backend can use Redis for shared request budgets and monthly report caching. Each feature has its own switch. Idle rate-limit buckets expire after two minutes. The backend Redis command timeout is 500 ms. Three consecutive limiter failures open the circuit for 30 seconds by default. Each instance then enforces its own budget. Readiness and liveness exclude Redis. Check `/actuator/health/dependencies` for Redis health. See the [Redis guide](docs/en/concepts.md#redis-and-caching).

| Method & Path | Auth | Notes |
|---|---|---|
| `POST /api/v1/auth/register` | Public | `201`, `409` — creates user + `THB` wallet + audit log |
| `POST /api/v1/auth/login` | Public | `200`, `401`, `423` — JWT in the body + refresh token in an `HttpOnly` cookie, or `{ mfaRequired, challengeToken }` when 2FA is on; 5 wrong passwords lock the account 15 min |
| `POST /api/v1/auth/login/mfa` | Public | `200`, `401`, `423` — second step: `{ challengeToken, code }` (TOTP or recovery code; 5 tries, 5 min) |
| `POST /api/v1/auth/refresh` | Public | `200`, `401`, `403` — rotates the refresh token cookie with `FOR UPDATE` lock; needs `X-XSRF-TOKEN`; reuse revokes all sessions |
| `POST /api/v1/auth/passkey/options`, `POST /api/v1/auth/passkey` | Public | `200`, `422` — sign in with a passkey: get a challenge, send what the device signed |
| `GET /api/v1/me/passkeys`, `POST …/options`, `POST …`, `DELETE …/{id}` | Bearer | passkeys of the user; adding one needs the password |
| `POST /api/v1/auth/password/forgot` | Public | `202` in any case — sends a link if the email has an account |
| `POST /api/v1/auth/password/reset` | Public | `204`, `422` — new password with the token of the link; signs out all devices |
| `POST /api/v1/auth/email/verify` | Public | `204`, `422` — confirms the email address with the token of the link |
| `POST /api/v1/me/email/verification` | Bearer | `202` — sends that link again, at most once a minute |
| `POST /api/v1/auth/logout` | Public | `204`, `403` — revokes the refresh token and clears its cookie (idempotent); needs `X-XSRF-TOKEN` |
| `GET /api/v1/me/sessions` | Bearer | `200` — the devices the user is signed in on |
| `DELETE /api/v1/me/sessions/{id}` | Bearer | `204`, `404` — signs one device out |
| `DELETE /api/v1/me/sessions` | Bearer | `204` — signs out all devices but this one |
| `GET /api/v1/wallets/me` | Bearer | `200`, `401` — authenticated user's wallet balance & status |
| `GET /api/v1/wallets/me/daily-limit` | Bearer | `200` — limit, used and remaining today (`Asia/Bangkok` day) |
| `POST /api/v1/me/password` | Bearer | `204`, `422` — change password; revokes every refresh token |
| `GET/POST /api/v1/me/aliases` · `DELETE /{id}` | Bearer | `201`, `409`, `422` — link a PromptPay phone or bank account to my wallet (mock, max 5) |
| `GET /api/v1/me/2fa` · `POST /2fa/setup` · `/2fa/enable` · `/2fa/disable` | Bearer | TOTP set-up (QR `otpauth://` URI), 10 recovery codes, turn off with password + code |
| `GET /api/v1/banks` | Bearer | `200` — supported Thai banks with account-number lengths |
| `POST /api/v1/recipients/lookup` | Bearer | `200`, `404`, `422` — masked name of the owner of a phone / account |
| `GET/POST /api/v1/recipients/saved` · `DELETE /{id}` | Bearer | saved recipients (max 50; saving again renames) |
| `POST /api/v1/topups` | Bearer + `Idempotency-Key` | `201`, `400`, `409`, `422` — simulated THB top-up |
| `POST /api/v1/transfers/otp` | Bearer | Request the verification method for the recipient and amount before submitting a transfer. |
| `POST /api/v1/transfers` | Bearer + `Idempotency-Key` | `201`, `403`, `404`, `409`, `422` — `recipient: { type: BANK_ACCOUNT\|PROMPTPAY_PHONE, bankCode, value }` (or legacy `recipientEmail`); daily limit `422 DAILY_LIMIT_EXCEEDED`; include `otp` and, for email, `otpChallengeId` |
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
| `GET /api/v1/admin/audit-archives` | `ADMIN` | `200` — months in object storage |
| `GET /api/v1/admin/audit-archives/{month}` | `ADMIN` | `200`, `404`, `503` — checks and reads one, `?entityId=&limit=` |
| `PUT /api/v1/admin/wallets/{id}/daily-limit` | `ADMIN` | `200` — `{ "dailyLimit": 20000.00 \| null, "reason": "..." }` |
| `POST /api/v1/admin/transfers/{id}/reversal` | `ADMIN` + `Idempotency-Key` | `201`, `409`, `422` — compensating ledger entries; once per transfer |
| `POST /api/v1/admin/reconciliation` | `ADMIN` | `200` — wallet balances vs ledger + double-entry invariants (`invariants[]`, `totalWalletBalance`, `totalTopups`) |
| `GET /api/v1/admin/transactions` | `ADMIN` | `200` — platform-wide customer transaction monitor (`?email=&type=&page=&size=`) |
| `GET /api/v1/admin/webhooks` · `POST /{id}/retry` | `ADMIN` | `200` — inspect payment webhook deliveries & idempotently replay |
| `GET /api/v1/admin/risk-alerts` · `POST /{id}/dismiss` · `/{id}/freeze` | `ADMIN` | `200` — review fraud/velocity alerts and dismiss or freeze flagged wallet |
| `GET /api/v1/summaries/daily` | Bearer | `200` — `?days=7` daily transfer In/Out totals (Kafka-backed) |
| `GET /api/v1/notifications/stream` | Bearer | `text/event-stream` — live `transfer-received` SSE notifications |
| `GET /api/v1/notifications` · `/unread-count` · `POST /{id}/read` · `/read-all` | Bearer | persistent inbox (money received, reversals) |
| `GET /api/v1/mailbox` | Bearer | simulated emails, newest first. This and the notification endpoints are served by the notification service |

The [default per-minute budgets](backend/src/main/resources/application.yml#L169-L174) allow 10 login, registration or 2FA login attempts per IP and 60 refresh or logout requests per IP. Transfers, top-ups and recipient lookups each allow 30 per user. Password and 2FA changes allow 10 per user. With `RATE_LIMIT_STORE=redis`, backend instances share buckets and [fall back to local limits](docs/en/concepts/rate-limit-fallback.md) during an outage. Requests over budget receive `429 RATE_LIMITED` with `Retry-After`.

Swagger UI (`dev` profile only): `http://localhost:8080/swagger-ui.html`

Prometheus metrics: `GET /actuator/prometheus` (unauthenticated — keep the backend port private). Custom meters: `wallet_transfers_completed_total`, `wallet_topups_completed_total`, `wallet_outbox_pending`, `wallet_outbox_oldest_pending_age_seconds`, `wallet_kafka_dlt_records_total`, `wallet_ratelimit_rejected_total`, `wallet_ratelimit_store_errors_total`, `wallet_reconciliation_mismatch_count`, `wallet_ledger_invariant_violations`, `wallet_reconciliation_last_run_seconds`, `wallet_ratelimit_circuit_state`, `wallet_ratelimit_fallback_decisions_total`. Probes: `/actuator/health/readiness` (DB), `/actuator/health/liveness`, `/actuator/health/dependencies` (DB + Redis). Alert rules (ledger mismatch / invariant violation, stale reconciliation, outbox lag, DLT records, backend down, 5xx rate, p95 latency) live in [`infra/prometheus/alerts.yml`](infra/prometheus/alerts.yml); firing alerts are listed on the Grafana dashboard.

---

## Quick Start (Local Development with Demo Data)

Three commands, each in its own terminal. Demo data is seeded automatically by the `dev` profile; no extra command and no `.env` file are needed.

### 0. One-time setup
- Start **Docker Desktop** and leave it running.
- Install frontend dependencies:
  ```powershell
  cd frontend; npm.cmd install
  ```

### 1. Terminal 1 — PostgreSQL 18, Kafka (KRaft) & Redis in Docker
```powershell
docker compose up -d --wait
```
`--wait` returns once every container is healthy; the containers keep running in the background.
- PostgreSQL 18: `localhost:5439` (DB `wallet`, user `wallet`, password `wallet`)
- PostgreSQL 18 of the notification service: `localhost:5441` (DB, user and password `notification`; `NOTIFICATION_DB_PORT` changes the port)
- Apache Kafka: `localhost:9092`
- Redis: `localhost:6379`

### 2. Terminal 2 — Backend (`dev` profile seeds the demo data)
```powershell
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```
*(Linux/macOS: `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`)*

Wait for `Started ...Application` on port `8080`. On startup Flyway creates the schema, then `DevDataSeeder` inserts the demo users and transactions (`wallet.seed.enabled: true`, `transfer-count: 450` in `application-dev.yml`). It seeds only once: if `alice@wallet.demo` already exists it is skipped, so restarts never duplicate data. The `dev` profile also supplies dev-only `JWT_PRIVATE_KEY`, `TOTP_ENCRYPTION_KEY` and `PAYMENT_WEBHOOK_SECRET` values. Swagger UI: `http://localhost:8080/swagger-ui.html`.

### 3. Terminal 3 — Frontend
```powershell
cd frontend; npm.cmd start
```
Open `http://localhost:4200` (proxies `/api/**` to `http://localhost:8080`) and sign in with a demo account, password **`DemoPass123!`**:

| Email | Role |
|---|---|
| `alice@wallet.demo` | `USER` |
| `bob@wallet.demo` | `USER` |
| `charlie@wallet.demo` | `USER` |
| `admin@wallet.demo` | `ADMIN` (opens `/admin`) |

More about the seeded data: [Dev Mock Data](#dev-mock-data-auto-seeded-in-dev-profile).

### Stop / reset
- Stop: `Ctrl+C` in terminals 2 and 3, then `docker compose down` (database data stays in the `postgres_data` volume).
- Fresh demo data: stop the backend, run `docker compose down -v` (**deletes all database data**), then start again from step 1.

### Shortcut: one command (`scripts/start-dev.ps1`)
Runs steps 0–3 above for you (Windows PowerShell):
```powershell
.\scripts\start-dev.ps1
```
What it does:
1. Checks that Docker is running.
2. Runs `npm install` in `frontend/` when `node_modules` is missing.
3. Runs `docker compose up -d --wait`. If another stack already owns port `6379`, it publishes `digital-wallet-redis` on a free port (`6380`–`6399`), like `verify-all.ps1`.
4. Opens three PowerShell windows, one of them for the **notification service** on port `8090`: **backend** (`dev` profile, with `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds` to avoid Java's "Unable to establish loopback connection" on Windows) and **frontend** (`npm start`). A service whose port (`8080` / `8090` / `4200`) is already in use is not started again.
5. Waits for all three ports, prints the URLs and demo logins, and opens `http://localhost:4200`.

Options: `-NoBrowser` (do not open the browser), `-TimeoutSeconds 600` (wait longer; the first backend build can take a few minutes, default `300`).

Stop the same way as above: `Ctrl+C` in the three windows, then `docker compose down`. The script never deletes data.

> The containerized stack below (`--profile app`) does **not** use the `dev` profile, so it starts with an empty database and no demo accounts.

### Alternative: whole stack in containers + Observability (Prometheus & Grafana)
```bash
cp .env.example .env   # then set JWT_PRIVATE_KEY, TOTP_ENCRYPTION_KEY, MESSAGE_ENCRYPTION_KEY, and PAYMENT_WEBHOOK_SECRET
docker compose --profile app up -d --build
docker compose --profile observability up -d   # Prometheus :9091, Alertmanager :9093, Grafana :3006 (admin/admin)
```
Open `http://localhost:8088` (served via hardened Nginx with CSP/security headers). Runs without the `dev` profile, so no demo data is seeded. The containerized backend uses Redis for rate limits and monthly summaries. The notification service uses it for live broadcasts and its own rate limits. Set `REDIS_HOST_PORT` to change the host binding if port 6379 is occupied.

### Load & Concurrency Benchmark (k6)
See [k6/README.md](k6/README.md) to run opposite-direction concurrent transfers, idempotency replays, and automatic post-load ledger reconciliation. Latest local run ([k6/RESULTS.md](k6/RESULTS.md)):

| Metric | Result |
|---|---|
| Load | 10 VUs opposite-direction + 2 VUs replay, 3 runs of 35 s, 6,000 to 12,000 requests each |
| Deadlocks / failed requests | **1** in 25 runs, fixed since / **1** request |
| Transfer latency | p95 **92–202 ms** (threshold < 750 ms), depending on what else the PC did |
| Idempotent replays with identical `transferId` | all |
| Post-load reconciliation | 0 wallet mismatches, transfer / reversal pairs balanced |
| Cost of the notification service | an emailed code arrives after about 0.05–0.4 s instead of at once |

### Configuration
| Env var | Default | Notes |
|---|---|---|
| `JWT_PRIVATE_KEY` | none (required) | RSA key (PKCS#8, base64) that signs access tokens; only the backend has it. `.env.example` shows how to make one. Replace it with `rotate-key.ps1` (below). The `dev` profile makes a new key at every start, so several backends need this set |
| `TOTP_ENCRYPTION_KEY` | none (required) | base64 of 32 bytes; encrypts stored 2FA secrets. Replace it only with `rotate-key.ps1` |
| `PII_ENCRYPTION_KEY` | derived from `TOTP_ENCRYPTION_KEY` | base64 of >= 32 bytes; encrypts stored phone and account numbers. Replace it only with `rotate-key.ps1` |
| `MESSAGE_ENCRYPTION_KEY` | none (required) | base64 of 32 bytes, the same for the backend and the notification service; encrypts emails (one-time codes) in the outbox and Kafka |
| `JWT_OTHER_PUBLIC_KEYS`, `TOTP_OTHER_KEYS`, `PII_OTHER_KEYS`, `MESSAGE_OTHER_KEYS` | none | comma-separated keys that are accepted but not used for new values, while a key is replaced |
| `PII_INDEX_KEY` / `AUDIT_CHAIN_KEY` | derived | keep the lookup hashes and the audit chain stable when their source key is replaced. Never change them |
| `REENCRYPTION_DELAY` | `PT5M` | how often the backend looks for values that are still encrypted with an old key |
| `KAFKA_REPLICATION_FACTOR` | `1` | copies of each topic; `docker-compose.kafka-cluster.yml` sets 3 |
| `OUTBOX_PUBLISHER` | `app` | who sends the events: the application, or `cdc` for Debezium (`docker-compose.cdc.yml`) |
| `BACKUP_INTERVAL_SECONDS`, `BACKUP_KEEP` | `21600`, `14` | only with `docker-compose.backup.yml` |
| `PAYMENT_WEBHOOK_SECRET` | none (required) | >= 32 bytes; HMAC-SHA256 secret for payment gateway webhooks (`dev` supplies a dev-only value) |
| `BACKEND_REPLICAS` / `NOTIFICATION_REPLICAS` | `1` | Compose: instances of the backend / the notification service |
| `NOTIFICATION_DB_PORT` | `5441` | Compose: host port of the notification service's database |
| `RATE_LIMIT_ENABLED` | `true` | |
| `RATE_LIMIT_STORE` | `memory` | `redis` for several instances (`REDIS_HOST`, `REDIS_PORT`, `REDIS_HEALTH_ENABLED`) |
| `TRANSFER_DAILY_LIMIT` | `50000.00` | per wallet per `Asia/Bangkok` day; admins can override per wallet |
| `TRANSFER_OTP_REQUIRED` | `true` | User-initiated transfers require TOTP for enrolled users or a mock email challenge bound to recipient and amount. |
| `MFA_STEP_UP_AMOUNT` | `10000.00` | When `TRANSFER_OTP_REQUIRED=false`, enrolled users still need a code at or above this amount. |
| `LOGIN_MAX_FAILED_ATTEMPTS` / `LOGIN_LOCK_DURATION` | `5` / `PT15M` | account lockout |
| `RECONCILIATION_ENABLED` | `true` | ledger vs balance check every 15 min |
| `SCHEDULED_TRANSFERS_ENABLED` | `true` | poller every 30 s |
| `OUTBOX_RETENTION_DAYS` | `7` | published outbox rows older than this are deleted nightly |
| `EXPIRED_DATA_CLEANUP_ENABLED` | `true` | nightly purge of expired OTP / MFA challenges and old mock emails |
| `CHALLENGE_CLEANUP_GRACE` / `MOCK_EMAIL_RETENTION` | `PT24H` / `P30D` | how long expired challenges (backend) / mock emails (notification service) are kept |
| `REDIS_HOST_PORT` | `6379` | Redis port published on the Docker host |
| `CACHE_STORE` | `memory` | Monthly report cache. The Compose app profile selects `redis`. |
| `CACHE_TTL` | `PT6H` | Lifetime of a report written to Redis. Local memory has no matching expiry. |
| `REDIS_ENABLED` | `false` | Notification service only. The Compose app profile enables live broadcasts and shared request budgets. |
| `DB_CONNECTION_TIMEOUT_MS` | `3000` | Hikari: fail fast (503) when no connection is available |
| `DB_STATEMENT_TIMEOUT` / `DB_LOCK_TIMEOUT` | `30s` / `5s` | per-connection Postgres guards (503 `DATABASE_BUSY`) |
| `OUTBOX_PUBLISH_AFTER_COMMIT` | `true` | send events right after their commit; `false`: only on the poll each second |
| `RATE_LIMIT_AUTH_PER_MINUTE` | `10` | login/register budget per IP (E2E stacks raise it) |
| `RATE_LIMIT_REFRESH_PER_MINUTE` | `60` | session renewals per IP; every page load needs one |
| `SESSION_MAX_SECONDS` | `43200` | after this time the user signs in again, however active |
| `AUDIT_ARCHIVE_KEEP_MONTHS`, `AUDIT_ARCHIVE_RETENTION`, `AUDIT_ARCHIVE_CRON` | `12`, `P5Y`, `0 30 4 * * *` | with `docker-compose.archive.yml`: months of the audit log that stay in PostgreSQL, how long an archive cannot be deleted, when the job runs |
| `PUBLIC_URL` | `http://localhost:8088` | address of the site in the links of emails |
| `PASSKEY_ORIGINS` | `PUBLIC_URL` | pages that may use passkeys, separated by commas |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | Mailpit | mail server of the notification service for real emails |
| `OTHER_BANK_URL`, `OTHER_BANK_API_KEY` | blank; Compose: the simulator `other-bank` | the other bank. Blank turns transfers to another bank off |
| `OTHER_BANK_GIVE_UP_AFTER` | `PT10M` | after this time without an answer the other bank is asked to cancel |
| `MAILPIT_PORT` | `8025` | Compose: where to read those emails, http://localhost:8025 |
| `SESSION_IDLE` | `PT15M` | a session without activity ends after this time; the page has the same limit |
| `SECURE_COOKIES` | `true` | `Secure` flag on the session cookies; set `false` only for plain HTTP on a host other than localhost |
| `RATE_LIMIT_REDIS_FAILURE_THRESHOLD` / `RATE_LIMIT_REDIS_OPEN_DURATION` | `3` / `PT30S` | Redis limiter circuit breaker |

---

### Backup and restore

```powershell
.\scripts\backup-db.ps1                                        # backups\wallet-<UTC time>.dump and its checksum
.\scripts\restore-db.ps1 -File backups\<file>.dump -DropAfter   # test it in a scratch database
```

Both scripts take `-Service notification` for the database of the notification service.

**Upgrading a database from before `V23`:** back it up, start the new versions, then run `.\scripts\move-notification-db.ps1`. It
copies the inbox and mailbox to the new database and checks them; `-DropOld` then removes the old tables for good. Until it has run,
users see an empty inbox.

Take a backup before an upgrade: migrations only go forward. To go back to the old version, stop the apps, run
`restore-db.ps1 -File <file> -TargetDatabase wallet -Force` and start the old version. Everything written after the backup is
lost. Keep the encryption keys with the backup: without them, the phone numbers, account numbers and 2FA secrets in it are
unreadable.

### Operations

Each of these is a separate exercise; nothing here is needed for development.

**Update without an outage.** `rolling-update.ps1` starts new instances next to the old ones, waits until they are healthy and
then stops the old ones one at a time. If the new ones do not get healthy, it removes them and the old ones never stopped.

```powershell
.\scripts\rolling-update.ps1 -Build                  # backend; -Service notification for the other one
```

Both versions use the database for a moment, so a migration must also suit the previous version. The update to `V24` is the
exception: older versions cannot read values that name their key (`v2:...`). Stop the backend and the notification service for that one.

**Replace a key.** Three steps, each followed by a rolling update, so every instance accepts the new key before one uses it.
Nobody is signed out. The backend re-encrypts stored values in batches; `wallet_encryption_old_values` shows how many are left.

```powershell
.\scripts\rotate-key.ps1 -Key Jwt -Step Prepare      # then Switch, then Finish; keys: Jwt, Totp, Pii, Message
Get-Help .\scripts\rotate-key.ps1                    # when to go on to the next step
```

**Return to a moment in the past.** With `docker-compose.pitr.yml`, PostgreSQL also archives its log. The restore goes into a
separate container and checks balances against the ledger. The script requests a WAL switch on the source when reachable.
The archive timeout is 60 seconds. Recovery depends on the available base backup and continuous archived WAL. See [recovery choices and PowerShell compatibility](docs/en/concepts.md#recovery-choices).

```powershell
docker compose -f docker-compose.yml -f docker-compose.pitr.yml up -d --wait
.\scripts\pitr-backup.ps1
# Choose a time after a completed base backup and within the archived WAL.
& {
    $PSNativeCommandArgumentPassing = 'Legacy'
    .\scripts\pitr-restore.ps1 -At '2026-12-23 10:29:59+07'
}
```

It covers the wallet database only, and the archive is on the same computer.

**Three Kafka brokers.** The [cluster overlay](docker-compose.kafka-cluster.yml) requests three replicas for new application topics and a minimum of two in-sync replicas. With `acks=all`, the producer waits for every current in-sync replica to acknowledge a write.
Use a fresh cluster for this exercise. Adding brokers does not automatically change the replica assignments of existing topics.

| Measured on this PC | Result |
|---|---|
| Rolling updates and three replaced keys under load | 6,700 transfers, no failed request, slowest 3.9 s |
| Notification instance killed | its users wait about 15 s for a code; the others notice nothing |
| Kafka partition leader killed | no failed request; the slowest code took 13 s |
| Two of three brokers killed | requests go on, events wait in the outbox; all sent 16 s after the brokers started again |
| Restore after deleted rows | 7 s with a small database |

**More exercises**, with measurements and what they show, are in [docs/operations.md](docs/operations.md):

| | |
|---|---|
| `scripts/dead-letters.ps1` | list failed events and send them again |
| `docker-compose.backup.yml` | regular backups, each one proven by a restore |
| `docker-compose.replica.yml`, `scripts/postgres-replica.ps1` | a second PostgreSQL server and failover |
| `docker-compose.cdc.yml` | Debezium sends the outbox |
| `scripts/k8s.ps1` | everything on a local Kubernetes cluster |
| `scripts/gitops.ps1` | the same cluster, released through Git with Argo CD |

[Service level objectives](docs/observability/slo.md) say how many failed or slow transfers are acceptable, and alert when
the error budget is used up too fast.

**Alerts** go to Alertmanager (`:9093`) and from there to a mock inbox (`:9099`). The [runbook](docs/observability/runbook.md) has a
section for each one.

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

### Local verification on Windows

The default script checks infrastructure, both Java projects, the Angular app and the browser flow. Security stages are opt-in via `-Security`, with `-DependencyCheck` as an additional switch. The local script shares development infrastructure and preserves its volumes. SonarQube Cloud runs separately. See [the workflow comparison](docs/en/concepts.md#which-workflow-should-i-look-for).
```powershell
.\scripts\verify-all.ps1            # infra checks, backend verify + PIT, frontend checks, Docker E2E
.\scripts\verify-all.ps1 -SkipE2E   # faster loop; see the script header for all switches
```

### Backend (Spotless, Checkstyle, ArchUnit, Testcontainers PG18 + Kafka, JaCoCo)
```bash
cd backend
./mvnw spotless:check checkstyle:check verify
./mvnw -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage   # PIT, report in target/pit-reports
```
`verify` includes `OpenApiContractSnapshotTest`: the generated OpenAPI document must equal [docs/openapi.json](docs/openapi.json), and the failure message lists breaking vs additive changes. After an intended API change: `./mvnw test -Dtest=OpenApiContractSnapshotTest -Dopenapi.snapshot.update=true`, then `npm run api:generate` in `frontend/`.
On Windows, if Kafka-backed tests fail with `Unable to establish loopback connection`, set `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'` (create the folder first). PIT additionally needs a short temp path (`-Djava.io.tmpdir=C:\tmp\pit` and `TEMP`/`TMP`); `verify-all.ps1` sets both.

### Notification service

Run this from the repository root to check the service and its side of the event and OpenAPI contracts.

```bash
cd notification-service
./mvnw spotless:check checkstyle:check verify
```

### Frontend (ESLint, Prettier, Vitest, Production Build, Playwright E2E)
```bash
cd frontend
npm run lint
npm run format:check
npm run api:check   # generated OpenAPI types up to date + hand-written models compatible
npm test -- --watch=false
npm run test:coverage  # alternative to the preceding command when collecting LCOV
npm run build
npm run e2e   # running test stack required, local frontend defaults to :4200, CI uses :8088
```
Set `E2E_ADMIN_EMAIL` / `E2E_ADMIN_PASSWORD` (e.g. the dev seeder's `admin@wallet.demo`) to include the admin backoffice in the accessibility run.

---

## Multi-Agent & Progress Tracking
- Canonical agent rules: [AGENTS.md](AGENTS.md) ([CLAUDE.md](CLAUDE.md), [GEMINI.md](GEMINI.md))
- Detailed build progress & commit log: [PROGRESS.md](PROGRESS.md)
