# Digital Wallet (Full Stack Monorepo)

[P0 observability setup, log queries and trace verification](docs/observability/p0.md)

[P1 trace links and dependency monitoring](docs/observability/p1.md)

Portfolio full-stack project with simulated THB money, built to demonstrate **money correctness under concurrency**, Clean Architecture with ArchUnit enforcement, hand-written SQL via Spring `JdbcClient`, PostgreSQL 18, Transactional Outbox + Apache Kafka (KRaft), and an Angular 22 Signals UI styled with Tailwind CSS v4.

[Quick start](#quick-start-local-development-with-demo-data) · [Architecture](#architecture) · [Money correctness](#concurrency--money-correctness-guarantees) · [API](#rest--sse-api-summary) · [Tests](#verification--testing)

---

## Tech Stack
- **Backend (`backend/`)**: Java 21, Maven Wrapper (`mvnw`), Spring Boot `4.2.0`, Spring `JdbcClient` (no JPA), PostgreSQL 18 (`uuidv7()`, `TIMESTAMPTZ`, `NUMERIC(19,2)`, `JSONB`), Flyway (`V1`–`V23` migrations), Spring Security (stateless JWT + rotated SHA-256 hashed refresh tokens with reuse detection, `USER`/`ADMIN` role isolation, in-memory or Redis rate limiting), Jakarta Validation, Spring for Apache Kafka, Micrometer + Prometheus, springdoc-openapi Swagger UI (`dev` profile only).
- **Notification service (`notification-service/`)**: a second Spring Boot application on the same stack. Inbox, live SSE and mock mailbox, fed only by Kafka events.
- **Frontend (`frontend/`)**: Angular `22.3` (standalone components + Signals + NgRx Store, Effects and Entity), Tailwind CSS v4 (Light Fintech Sapphire -> Ocean Teal theme), responsive layout (desktop sidebar + mobile bottom navigation), `proxy.conf.json`, Vitest, Playwright E2E, `angular-eslint`, Prettier.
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
├── scripts/verify-all.ps1  # runs every CI gate locally, no push needed
├── .github/workflows/   # backend-ci.yml, frontend-ci.yml, e2e.yml, sonar.yml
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
| How do the PostgreSQL tables relate? | [Database ER diagram](#database-er-diagram) |
| Where does a page get its data? | [Angular project structure](#angular-project-structure) |
| What runs inside the backend? | [Spring Boot modular monolith](#spring-boot-modular-monolith) |
| What runs outside it, and why? | [Notification service](#notification-service) |
| How do the two applications implement Clean Architecture? | [Clean Architecture across a transfer](#clean-architecture-across-a-transfer) |
| What happens after commit? | [Runtime dependencies](#runtime-dependencies) and [transfer sequence](#transfer-one-transaction-then-asynchronous-side-effects) |

### Database ER diagram

[Open the full-size PostgreSQL diagram](docs/architecture/postgresql-erd.svg) to zoom in on individual keys. The diagram covers **32 tables and 35 foreign keys** of [Flyway V1–V23](backend/src/main/resources/db/migration/) on PostgreSQL 18: 24 application tables, six Spring Batch metadata tables, and `notifications` and `mock_emails`, which are in the notification service's own database. Flyway manages its own migration history separately.

[![PostgreSQL ER diagram showing user and wallet ownership, transfers, reversals, top-ups, ledger entries, event storage and Spring Batch metadata](docs/architecture/postgresql-erd.svg)](docs/architecture/postgresql-erd.svg)

Read each arrow from the referenced parent to the child. The label names the child's foreign key. `0..1` means the parent can have at most one matching child, while `0..*` allows many. A trailing `?` means the child can omit that reference. The diagram focuses on keys. Open the SVG directly and hover over a table for its complete column list.

Each module's tables are in a PostgreSQL schema with its name since `V20` (`identity.users`, `ledger.wallets`); Flyway and Spring Batch use `public`. The notification service has its own database, so no foreign key can point there; `V23` drops its old, empty tables from this one.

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
| Screen state | [transfer](frontend/src/app/features/transfer/) | The container keeps form input, the retry key and the uncertain-outcome flag in Signals. Children in `ui/` receive values and emit actions. |
| Screen rules | [transfer/domain](frontend/src/app/features/transfer/domain/) | Pure functions handle screen-specific decisions. The top-level [domain](frontend/src/app/domain/) holds reusable business types and contracts. |
| Shared state | [wallet state](frontend/src/app/core/state/wallet/) and [history data access](frontend/src/app/features/history/data-access/) | NgRx effects handle loading. The history reducer uses NgRx Entity to manage records. A transfer submission goes directly through its facade. |
| Transport | [core/api](frontend/src/app/core/api/) and [interceptors](frontend/src/app/core/interceptors/) | HTTP services work with DTOs. The app registers error, authentication and resilience interceptors. |
| Mapping | [data/repositories](frontend/src/app/data/repositories/) | Repository implementations convert DTOs into entities and expose failures through `Either`. |

The [ESLint boundaries rule](frontend/eslint/architecture-boundaries.js) checks imports. Keep feature code independent of other features and keep Angular imports out of the domain. For the auth exception, test providers and a worked example, see the [frontend architecture guide](docs/frontend-architecture.md).

### Spring Boot modular monolith

![Twelve backend modules in dependency order, each used only through its api package, with config wiring them and one database behind them](docs/architecture/spring-boot.svg)

| Package | Responsibility | Source example |
| --- | --- | --- |
| `adapter.in.web` | Validate the HTTP request and pass the authenticated identity to the use case. | [TransferController](backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java) |
| `application.usecase` | Coordinate business rules and transaction boundaries. Controllers call concrete use cases directly. | [TransferUseCase](backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java) |
| `domain` | Represent business data and errors in plain Java. | [Models](backend/src/main/java/com/example/wallet/transfer/domain/model/) and [exceptions](backend/src/main/java/com/example/wallet/transfer/domain/exception/) |
| `application.port.out` | Define operations that the application needs from infrastructure. | [WalletRepository](backend/src/main/java/com/example/wallet/ledger/application/port/out/WalletRepository.java) |
| `adapter.out.persistence` | Implement ports using handwritten SQL and Spring `JdbcClient`. | [JdbcWalletRepository](backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java) |
| `adapter.out.messaging` | Publish committed outbox events and clean up published rows. | [OutboxEventPublisher](backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) |
| `adapter.in.kafka` | Process daily summaries and risk alerts in separate consumer groups. | [RiskAlertConsumer](backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java) |
| `adapter.in.scheduling` and `adapter.in.batch` | Run periodic work and generate monthly statements. | [Scheduled jobs](backend/src/main/java/com/example/wallet/scheduling/adapter/in/scheduling/) and [MonthlyStatementJobConfig](backend/src/main/java/com/example/wallet/reporting/adapter/in/batch/MonthlyStatementJobConfig.java) |

[ArchitectureTest](backend/src/test/java/com/example/wallet/ArchitectureTest.java) checks that the domain stays independent of Spring and the outer layers, that the application avoids adapter and configuration dependencies, and that domain exceptions are unchecked. [Flyway migrations](backend/src/main/resources/db/migration/) record schema evolution, including the audit hash chain in V16, outbox trace context in V17 and batch metadata and monthly statements in V18.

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

[notification-service/](notification-service/) was the backend's `notification` module. It is the one part taken out as a service, because money never depends on it: a transfer commits whether or not the recipient can be told about it.

| Question | Answer |
| --- | --- |
| How does the backend reach it? | Only through events. [OutboxNotificationRequests](backend/src/main/java/com/example/wallet/notification/adapter/out/messaging/OutboxNotificationRequests.java) writes a request to the outbox in the caller's transaction and sends it right after the commit. The service asks the backend over HTTP only for the public keys of access tokens. |
| What if it is down? | Transfers go on. Events wait in Kafka and are handled once it is back. Emailed codes wait too, so a new transfer that needs one cannot be confirmed meanwhile. |
| What if an event arrives twice? | [NotificationConsumers](notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) stores each event id in the transaction of its effect and skips the second one. |
| Who owns the data? | The service, in its own PostgreSQL server (`notification-postgres`) with its own Flyway history. Neither side can read the other's tables. |
| Who can read an emailed code on its way? | Only the service: the backend encrypts emails with `MESSAGE_ENCRYPTION_KEY` before they reach the outbox and Kafka. The mock mailbox stores them readable. |
| Can several run? | Yes: `NOTIFICATION_REPLICAS`, up to 3 (Kafka partitions). An event reaches one instance, a browser is connected to maybe another, so instances pass live updates on through Redis Pub/Sub. If one dies suddenly, Kafka gives its partitions to the others after about 15 seconds; nothing is lost. |
| How does it know the user? | It checks the access token itself with the public key that the wallet publishes at `/.well-known/jwks.json`. It cannot sign tokens. It keeps the last known keys while the wallet is down and fetches new ones when a token names an unknown key. |
| How does the browser find it? | It does not. Nginx (or the dev proxy) sends `/api/v1/notifications` and `/api/v1/mailbox` there. |
| What keeps both sides in step? | JSON schemas in [docs/events](docs/events/), tested by the sender and by the receiver, and [docs/openapi-notification.json](docs/openapi-notification.json) for the frontend. |

**What it costs.** Emails arrive a moment after the request instead of with it, so the frontend asks until they are there ([wait-for-email.ts](frontend/src/app/shared/mock-email/wait-for-email.ts)). Some small classes exist twice (request id, token check, error format). There is a second database to back up, a second set of rate limits, and a key both sides must share. A backup of both databases is not from the same instant, so after a restore the inbox can miss messages or repeat some; money is only in the wallet's database.

### Transfer: one transaction, then asynchronous side effects

[![Money transfer sequence showing the sender's Angular receipt, Spring Boot transaction, PostgreSQL outbox, Kafka delivery and recipient's live notification](docs/architecture/transfer-sequence.svg)](docs/architecture/transfer-sequence.svg)

[Open the full-size sequence diagram](docs/architecture/transfer-sequence.svg). The two Angular lanes represent different users. The notification listener runs in the notification service, the other Spring Boot lanes in the backend. The diagram shows one possible delivery order after commit.

1. **Confirm the payment.** [TransferComponent](frontend/src/app/features/transfer/transfer.component.ts) requests the verification method at `POST /api/v1/transfers/otp`. It submits the confirmed payment to `POST /api/v1/transfers` with the bearer token, `Idempotency-Key` and any required verification data.
2. **Return the sender's receipt.** Once PostgreSQL commits the transfer and outbox row, the API can return `201 Created`. Angular navigates to `/transfer/receipt/:id` using the returned transfer ID. The sender does not wait for Kafka or the recipient's browser.
3. **Publish and consume.** The [outbox publisher](backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) waits for broker acknowledgement before marking the event published. The [notification listener](notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) checks the event ID for its consumer group, skips duplicates and inserts the recipient's notification. It pushes over SSE after its transaction has committed, when the insert produced a new notification.
4. **Notify the recipient.** [NotificationStreamService](frontend/src/app/core/notifications/notification-stream.service.ts) listens for `transfer-received` on the authenticated `GET /api/v1/notifications/stream` connection. The [app shell](frontend/src/app/layout/app-shell.component.ts) shows a toast, the [bell](frontend/src/app/shared/notifications/notification-bell.component.ts) refreshes and an open [dashboard](frontend/src/app/features/dashboard/dashboard.component.ts) reloads wallet data. If the recipient is offline, the saved notification is available in the inbox after the listener transaction commits.

<details>
<summary>Backend sequence with SQL locks and additional Kafka consumers</summary>

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant T as TransferController
    participant U as TransferUseCase
    participant DB as PostgreSQL
    participant P as OutboxEventPublisher
    participant K as Kafka
    participant N as Notification / DailySummary / RiskAlert consumers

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
    N->>DB: INSERT processed_events (group, event_id) -- duplicate? skip
    N->>DB: Store notification / update daily summary / apply risk rules
    Note over N: Notification listener attempts SSE delivery to recipient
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
4. **Transactional Outbox (No Dual Writes)**: Transfers never call `KafkaTemplate.send()` directly. They insert into `outbox_events` inside the same DB transaction; `OutboxEventPublisher` polls with `FOR UPDATE SKIP LOCKED` and marks `published_at` only after broker acknowledgement.
5. **At-Least-Once Consumer Deduplication & DLT**: Kafka consumers deduplicate by `(consumer_group, event_id)` in `processed_events`. Poison messages retry via `FixedBackOff` and route to `wallet.transfer.completed.DLT`.
6. **Scheduled Transfers Run Exactly Once per Occurrence**: each due schedule is locked with `FOR UPDATE SKIP LOCKED` and executed through the normal transfer path with the idempotency key `sched-<id>-<occurrence epoch>`, in the same transaction that advances `next_run_at`. Parallel workers or a retry after a crash cannot debit twice.
7. **Freeze Serializes with Money Movement**: admin freeze/unfreeze locks the wallet row, so it cannot interleave with an in-flight top-up or transfer.
8. **Refresh Token Reuse Detection**: presenting an already-rotated refresh token revokes every session of that user.
   - The token is in an `HttpOnly`, `Secure`, `SameSite=Strict` cookie for `/api/v1/auth` only, so page scripts cannot read it. `/refresh` and `/logout` also need the `XSRF-TOKEN` cookie's value in the `X-XSRF-TOKEN` header. The access token (15 min) is only in the memory of the page; after a reload the page gets a new one with the cookie. A token rotated less than 10 seconds ago is still accepted once more, because a reload can cancel the answer; reuse after that ends every session of the user.
   - A session ends after 15 minutes without mouse, touch or keyboard (the page asks one minute before), and 12 hours after signing in, however active. The page checks the first limit, the server the second (`refresh_tokens.session_started_at`).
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

Every code is listed once in `ApiErrorCode` (a test scans the sources so the list cannot drift), published as the `ProblemDetail.code` enum in [docs/openapi.json](./docs/openapi.json) and generated into a TypeScript union the frontend message catalog is typed against.

Redis is used only for rate-limit buckets (no cached business data, so nothing can go stale; idle buckets expire after 2 minutes). Commands time out after 500 ms; after 3 consecutive failures a circuit breaker stops calling Redis for 30 s and each instance limits with its own in-memory buckets (degraded, not open). Readiness/liveness probes exclude Redis, so a Redis outage never takes the API out of rotation; `/actuator/health/dependencies` still shows it.

| Method & Path | Auth | Notes |
|---|---|---|
| `POST /api/v1/auth/register` | Public | `201`, `409` — creates user + `THB` wallet + audit log |
| `POST /api/v1/auth/login` | Public | `200`, `401`, `423` — JWT in the body + refresh token in an `HttpOnly` cookie, or `{ mfaRequired, challengeToken }` when 2FA is on; 5 wrong passwords lock the account 15 min |
| `POST /api/v1/auth/login/mfa` | Public | `200`, `401`, `423` — second step: `{ challengeToken, code }` (TOTP or recovery code; 5 tries, 5 min) |
| `POST /api/v1/auth/refresh` | Public | `200`, `401`, `403` — rotates the refresh token cookie with `FOR UPDATE` lock; needs `X-XSRF-TOKEN`; reuse revokes all sessions |
| `POST /api/v1/auth/logout` | Public | `204`, `403` — revokes the refresh token and clears its cookie (idempotent); needs `X-XSRF-TOKEN` |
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

Rate limits (per minute): login/register/2FA login 10 per IP, refresh/logout 30 per IP, transfers, top-ups and recipient lookups 30 per user, password/2FA changes 10 per user. Buckets live in memory or, with `RATE_LIMIT_STORE=redis`, in Redis (shared by all instances; degrades to per-instance buckets behind a circuit breaker if Redis is down). Over the limit: `429 RATE_LIMITED` with `Retry-After`.

Swagger UI (`dev` profile only): `http://localhost:8080/swagger-ui.html`

Prometheus metrics: `GET /actuator/prometheus` (unauthenticated — keep the backend port private). Custom meters: `wallet_transfers_completed_total`, `wallet_topups_completed_total`, `wallet_outbox_pending`, `wallet_outbox_oldest_pending_age_seconds`, `wallet_kafka_dlt_records_total`, `wallet_ratelimit_rejected_total`, `wallet_ratelimit_store_errors_total`, `wallet_reconciliation_mismatch_count`, `wallet_ledger_invariant_violations`, `wallet_reconciliation_last_run_seconds`, `wallet_ratelimit_circuit_state`, `wallet_ratelimit_fallback_decisions_total`. Probes: `/actuator/health/readiness` (DB), `/actuator/health/liveness`, `/actuator/health/dependencies` (DB + Redis). Alert rules (ledger mismatch / invariant violation, stale reconciliation, outbox lag, DLT records, backend down, 5xx rate, p95 latency) live in [`infra/prometheus/alerts.yml`](./infra/prometheus/alerts.yml); firing alerts are listed on the Grafana dashboard.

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
Open `http://localhost:8088` (served via hardened Nginx with CSP/security headers). Runs without the `dev` profile, so no demo data is seeded. The containerized backend uses Redis (`:6379`, override the host port with `REDIS_HOST_PORT` if another stack owns it) for rate limits.

### Load & Concurrency Benchmark (k6)
See [k6/README.md](./k6/README.md) to run opposite-direction concurrent transfers, idempotency replays, and automatic post-load ledger reconciliation. Latest local run ([k6/RESULTS.md](./k6/RESULTS.md)):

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
| `REDIS_HOST_PORT` | `6379` | host port of the compose Redis (change if another stack owns 6379) |
| `DB_CONNECTION_TIMEOUT_MS` | `3000` | Hikari: fail fast (503) when no connection is available |
| `DB_STATEMENT_TIMEOUT` / `DB_LOCK_TIMEOUT` | `30s` / `5s` | per-connection Postgres guards (503 `DATABASE_BUSY`) |
| `OUTBOX_PUBLISH_AFTER_COMMIT` | `true` | send events right after their commit; `false`: only on the poll each second |
| `RATE_LIMIT_AUTH_PER_MINUTE` | `10` | login/register budget per IP (E2E stacks raise it) |
| `RATE_LIMIT_REFRESH_PER_MINUTE` | `60` | session renewals per IP; every page load needs one |
| `SESSION_MAX_SECONDS` | `43200` | after this time the user signs in again, however active |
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
separate container and checks every balance against the ledger; the live database is only read. At most about a minute of
changes is lost if the server itself is lost.

```powershell
docker compose -f docker-compose.yml -f docker-compose.pitr.yml up -d --wait
.\scripts\pitr-backup.ps1
.\scripts\pitr-restore.ps1 -At '2026-12-23 10:29:59+07'   # -Remove deletes the copy
```

It covers the wallet database only, and the archive is on the same computer.

**Three Kafka brokers.** `docker-compose.kafka-cluster.yml` keeps three copies of every topic and accepts an event when two have it.
Use it with an empty Kafka: existing topics keep one copy.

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

### Everything at once (same gates as CI, no push needed)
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
`verify` includes `OpenApiContractSnapshotTest`: the generated OpenAPI document must equal [docs/openapi.json](./docs/openapi.json), and the failure message lists breaking vs additive changes. After an intended API change: `./mvnw test -Dtest=OpenApiContractSnapshotTest -Dopenapi.snapshot.update=true`, then `npm run api:generate` in `frontend/`.
On Windows, if Kafka-backed tests fail with `Unable to establish loopback connection`, set `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'` (create the folder first). PIT additionally needs a short temp path (`-Djava.io.tmpdir=C:\tmp\pit` and `TEMP`/`TMP`); `verify-all.ps1` sets both.

### Frontend (ESLint, Prettier, Vitest, Production Build, Playwright E2E)
```bash
cd frontend
npm run lint
npm run format:check
npm run api:check   # generated OpenAPI types up to date + hand-written models compatible
npm test -- --watch=false
npm run build
npm run e2e   # requires Docker + Backend (:8080) + Frontend (:4200) running; includes axe WCAG 2.1 AA checks
```
Set `E2E_ADMIN_EMAIL` / `E2E_ADMIN_PASSWORD` (e.g. the dev seeder's `admin@wallet.demo`) to include the admin backoffice in the accessibility run.

---

## Multi-Agent & Progress Tracking
- Canonical agent rules: [AGENTS.md](./AGENTS.md) ([CLAUDE.md](./CLAUDE.md), [GEMINI.md](./GEMINI.md))
- Detailed build progress & commit log: [PROGRESS.md](./PROGRESS.md)
