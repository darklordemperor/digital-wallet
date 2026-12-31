# How the wallet works

**English** · [ภาษาไทย](../th/concepts.md) · [Languages](../../README.md)

[Back to the README](../../README.en.md) · [System overview](../architecture/system-overview.svg) · [Database diagram](../architecture/postgresql-erd.svg)

[Redis](#redis-and-caching) · [Kafka](#after-the-payment) · [Observability](#finding-a-delay) · [Spring Boot backend](#spring-boot-backend) · [Angular frontend](#angular-frontend) · [Database and infrastructure](#database-and-infrastructure) · [Recovery choices](#recovery-choices)

[Testing and continuous integration](#testing-and-continuous-integration) · [Workflow comparison](#which-workflow-should-i-look-for)

Mali has **100 THB** in a simulated wallet. She sends **70 THB** to Arun. Her screen freezes, she tries again, and Arun's notification arrives late. How many times did she pay?

**Once, if the retry carries the same payment details and key.** Three things can happen at different times. The database records the payment, Mali's browser receives the result, and Arun's browser displays a notification. A delay in one tells us little about the others.

Follow the story and pictures for the main ideas. For a code walkthrough, open the linked files in order. The amounts are illustrative and the examples assume active wallets and valid approvals.

## Sign-in, safeguards and background work

Before Mali sends money, the wallet checks her identity and permissions. During the payment it checks her available funds and daily allowance. Later, reporting and review jobs can read the committed records. Use these guides to follow each step or investigate a failure.

| Area | Concept guides |
| --- | --- |
| Identity and access | [Password hashing with BCrypt](concepts/passwords.md) · [Account lockout](concepts/account-lockout.md) · [Multi-factor login](concepts/mfa.md) · [TOTP and recovery codes](concepts/totp.md) · [JWT access tokens](concepts/jwt.md) · [JWKS and signing key rotation](concepts/jwks.md) · [Role-based access control](concepts/rbac.md) · [Transfer OTP and payment approval](concepts/transfer-otp.md) · [Password reset and email links](concepts/email-links.md) · [Passkeys (WebAuthn)](concepts/passkeys.md) |
| Browser sessions | [Refresh token rotation](concepts/refresh-tokens.md) · [Refresh token reuse detection](concepts/refresh-reuse.md) · [HttpOnly cookies and CSRF](concepts/csrf.md) · [Angular authentication interceptor](concepts/auth-interceptor.md) · [Sharing refresh requests across tabs](concepts/refresh-coordination.md) · [Idle sessions and signed-in devices](concepts/server-sessions.md) |
| API resilience | [Rate limiting and HTTP 429](concepts/rate-limiting.md) · [Token bucket and distributed limits](concepts/token-bucket.md) · [Redis circuit breaker and fallback](concepts/circuit-breaker.md) · [HTTP timeouts and retry backoff](concepts/http-retries.md) · [Problem Details and request IDs](concepts/problem-details.md) · [Kafka retries and dead-letter topics](concepts/dead-letter.md) |
| Caching | [Caching closed-month summaries](concepts/caching.md) · [Cache refresh, eviction and expiry](concepts/cache-invalidation.md) · [Cache failures and database fallback](concepts/cache-fallback.md) |
| Data protection and integrity | [Encrypted personal data and lookup indexes](concepts/personal-data.md) · [Audit trail verification](concepts/audit-chain.md) · [Ledger reconciliation and snapshots](concepts/reconciliation.md) · [Old audit months in object storage](concepts/cold-storage.md) |
| Payment policies and automation | [Daily transfer limits](concepts/daily-limits.md) · [Post-transfer risk alerts](concepts/risk-alerts.md) · [Scheduled payments and worker coordination](concepts/scheduled-transfers.md) · [Saga: a transfer to another bank](concepts/saga.md) |

## From click to receipt

**Explore the code** · [Clean Architecture](concepts/clean-architecture.md) · [Dependency injection](concepts/dependency-injection.md) · [Modular monolith](concepts/modular-monolith.md)

**Who decides whether the payment succeeds?** Angular collects Mali's instructions. The backend identifies her from her signed login token and checks the rules. PostgreSQL commits the changes together. Only then can a successful response tell the browser the payment went through.

![The transfer crosses Angular and Spring Boot layers before reaching PostgreSQL](../architecture/clean-architecture.svg)

Read the arrows as calls. An interface describes what the caller needs. An adapter supplies the implementation, such as an HTTP request or a SQL query. This separation lets a screen test supply a simulated API response and lets the backend keep balance rules in one place.

| Step | Responsibility | Open the implementation |
| --- | --- | --- |
| 1. Confirm | The screen holds the form, pending payment key and submission state. The facade gives the screen one place to call transfer operations. | [TransferComponent](../../frontend/src/app/features/transfer/transfer.component.ts) → [TransferFacade](../../frontend/src/app/features/transfer/data-access/transfer.facade.ts) |
| 2. Send | The use case calls a repository contract. Angular's providers choose the implementation. The adapter calls the HTTP client and translates the result into success or failure. | [SendTransferUseCase](../../frontend/src/app/domain/usecases/transfer/send-transfer.use-case.ts) → [contract](../../frontend/src/app/domain/repositories/transfer.repository.ts) → [implementation](../../frontend/src/app/data/repositories/transfer.repository.impl.ts) → [WalletApiService](../../frontend/src/app/core/api/wallet-api.service.ts) |
| 3. Authorize | `POST /api/v1/transfers` receives the recipient, amount and retry key. The authenticated principal supplies the sender. | [TransferController](../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java) → [TransferUseCase](../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java) |
| 4. Record | The transfer module coordinates the operation. The ledger module owns wallet balances and the matching debit and credit records. | [LedgerPosting](../../backend/src/main/java/com/example/wallet/ledger/api/LedgerPosting.java) · [transfer storage](../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java) |

**Where would a change belong?** A new confirmation layout belongs in Angular. A rule that must hold for every client belongs on the server. For example, hiding the Send button helps Mali avoid double clicks, but a second browser can still send a request.

The backend is a **modular monolith**. Its modules run together and can share a database transaction. Each module owns its tables and exposes operations through its API. The notification service runs separately. Explore the [Angular source map](../architecture/angular.svg), [frontend conventions](../frontend-architecture.md), [Spring module map](../architecture/spring-boot.svg) and [module boundary tests](../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java).

## Two payments, one balance

**Explore the code** · [Decimal money and PostgreSQL constraints](concepts/money.md) · [Database transactions](concepts/transactions.md) · [Paired ledger entries](concepts/double-entry.md) · [Concurrency and race conditions](concepts/concurrency.md) · [Pessimistic row locking](concepts/row-locks.md) · [Deadlock prevention](concepts/deadlocks.md) · [Idempotency and safe retries](concepts/idempotency.md)

**What if Mali also sends 50 THB from another tab?** Either payment fits her original balance. Together they would spend 120 THB. If both requests checked the original 100 THB independently, both could approve a payment.

The database gives one transaction exclusive access to the wallet rows for updates. The other waits. If the 70 THB payment commits first, the next check sees 30 THB and rejects the 50 THB payment. If the 50 THB payment wins, the 70 THB payment fails instead.

### Why the order of locks matters

Imagine Mali and Arun sending money to each other at the same time. A **deadlock** occurs if each holds a lock the other needs and neither can proceed. The diagram assumes Mali's wallet ID sorts first.

```mermaid
flowchart TB
    subgraph risk["If each request locks its sender first"]
        A["Mali to Arun holds Mali"] -->|waits for Arun| B["Arun to Mali holds Arun"]
        B -->|waits for Mali| A
    end
    subgraph ordered["Wallet code uses the same ID order in both directions"]
        C["First request locks Mali"] --> D["Locks Arun and completes"]
        E["Second request waits for Mali"] --> F["Locks Mali, then Arun"]
        D -->|releases both| F
    end
```

[JdbcWalletRepository.lockWallets](../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java) uses this query for either direction. The named parameters hold the two wallet IDs.

```sql
SELECT id, user_id, balance, currency, status, created_at, updated_at
FROM ledger.wallets
WHERE id IN (:firstId, :secondId)
ORDER BY id ASC
FOR NO KEY UPDATE
```

Sorting by ID removes this circular wait between opposite transfers. Requests can still wait for busy rows, and other lock patterns can still cause deadlocks. The trade-off is that payments involving a busy wallet take turns.

### What if the reply disappears?

A lock answers **who goes first**. An idempotency key identifies **which payment this is**. Even two perfectly serialized requests could charge twice if the server treated a retry as a new payment.

After locking, [TransferUseCase.execute](../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java) looks up the sender wallet and key, then compares a fingerprint of the payment details.

| Request | Outcome |
| --- | --- |
| New key, 70 THB to Arun | Check the wallet status, available funds, limits and any required approval. Record the payment if allowed. |
| Same key, same details after success | Return the original result. Mali still has 30 THB. |
| Same key, changed amount or recipient | Return HTTP 409 because the key already identifies a different instruction. |
| New key, same details | Treat it as another payment subject to all checks. In this example 30 THB cannot cover another 70 THB. |

The [transfer screen](../../frontend/src/app/features/transfer/transfer.component.ts) keeps the key with the pending payment. Look for `outcomeUnknown` and `idempotencyKey`. A lost reply leaves the browser uncertain even if the database has committed.

**What gets saved together?** One transaction updates both balances, records the transfer, writes a 70 THB debit and a 70 THB credit, records an audit entry and stores an event for later delivery. A rollback discards the whole set. The two wallets together retain the same total. Java uses `BigDecimal` and PostgreSQL uses `NUMERIC(19,2)` for money.

[TransferIntegrationTest](../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java) covers competing transfers from one wallet, opposite directions, simultaneous duplicates, and the ledger, audit and event records. These scenarios exercise different guarantees. Checking the final total alone would miss a duplicated payment that debited and credited both sides twice.

## State and rendering

**Explore the code** · [Angular Signals](concepts/signals.md) · [Computed Signals](concepts/computed.md) · [NgRx Store and reducers](concepts/ngrx-store.md) · [NgRx Effects and RxJS](concepts/ngrx-effects.md) · [NgRx Entity](concepts/ngrx-entity.md) · [OnPush rendering](concepts/onpush.md) · [List rendering and stable IDs](concepts/list-tracking.md)

**Mali opens History and quickly changes the date filter. Which results should she see?** The latest search should win, even if the earlier request takes longer. Pressing **Load more** twice is different. Both clicks ask for the same next page, so only one request is needed.

![Angular screens, state, use cases and HTTP adapters](../architecture/angular.svg)

**State** is what the application remembers. A Signal gives Angular a value it can observe. NgRx stores related values and coordinates changes across actions. The History screen uses both.

| What the user sees | Where it lives | Why |
| --- | --- | --- |
| An export in progress or a selected statement month | Local signals in [HistoryComponent](../../frontend/src/app/features/history/history.component.ts) | Only this screen needs these values. |
| Rows, filters, loading state, errors and the next page marker | [NgRx history reducer](../../frontend/src/app/features/history/data-access/history.reducer.ts) | One place defines when to replace, merge or clear rows. |
| Whether more rows are available | [HistoryFacade](../../frontend/src/app/features/history/data-access/history.facade.ts) exposes `selectSignal` values | The template can read the store without maintaining a second copy. |
| A filtered list of saved bank recipients | [TransferFormComponent](../../frontend/src/app/features/transfer/ui/transfer-form.component.ts) uses `computed` | Angular reuses the derived value until a signal it reads changes. |

### Follow a filter change

1. The [facade](../../frontend/src/app/features/history/data-access/history.facade.ts) dispatches an action describing the new filters.
2. An [effect](../../frontend/src/app/features/history/data-access/history.effects.ts) performs the asynchronous work. For a first page, `switchMap` stops listening to the old request when a new one begins. This does not guarantee the server stopped working. For another page, `exhaustMap` ignores repeated clicks while a request is active.
3. The [reducer](../../frontend/src/app/features/history/data-access/history.reducer.ts) checks the user and filter key on the response. Switching accounts clears the previous collection. NgRx Entity stores rows by ID. `setAll` replaces the first page and `upsertMany` updates known rows or adds new ones on later pages.
4. The screen reads the new selection. A failed request produces an error state so the user can retry.

### When can Angular reuse a row?

The [history template](../../frontend/src/app/features/history/history.component.ts) uses `OnPush` and `@for (tx of items(); track tx.id)`. When a signal read by the template changes, Angular can check the component while skipping unrelated clean subtrees. Tracking by transaction ID lets it reuse the on-screen elements for existing transactions even when the array changes.

**Entity IDs** keep records distinct in memory. **Tracking IDs** let Angular match elements while a loop stays on screen. During a slow **Load more**, the [loading branch](concepts/template-control-flow.md) replaces both lists with placeholders. The earlier records remain in the store, but Angular creates new elements for them when the response arrives. Paging limits the size of each request while the displayed collection keeps growing.

See the [store tests](../../frontend/src/app/features/history/data-access/history.store.spec.ts) for rapid clicks, filter changes, account switches and retries. To inspect rendering separately, record **Load more** in browser performance tools and inspect the first row in Elements. The tests check behavior, not frame times.

## Loading history in batches

**Explore the code** · [N+1 queries and batch loading](concepts/n-plus-one.md) · [Cursor pagination](concepts/cursor-pagination.md)

**Why could a page of ten payments need eleven queries?** Suppose a server reads ten transactions with one query and then looks up the other person's name separately for each row. That is one initial query plus N extra queries, often called **N+1**. Looking up each transfer note individually would add another ten.

[GetTransactionHistoryUseCase](../../backend/src/main/java/com/example/wallet/ledger/application/usecase/GetTransactionHistoryUseCase.java) requests one more row than the page size to see whether there is another page. The [ledger query](../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcLedgerEntryRepository.java) orders by creation time and then ID, newest first. A cursor is a bookmark containing both values, so two transactions with the same timestamp can still be distinguished.

```mermaid
flowchart TD
    P["One history page"] --> S["Collect distinct IDs"]
    S --> U["Look up all people in one query"]
    S --> N["Look up all transfer notes in one query"]
    U --> M["Match by ID in memory"]
    N --> M
    M --> R["Return rows in ledger order"]
```

[TransactionDescriber.describe](../../backend/src/main/java/com/example/wallet/ledger/application/usecase/TransactionDescriber.java) collects two sets of IDs before formatting any rows. Each nonempty set triggers one batch lookup. The arrows show data dependencies, with no requirement for parallel execution.

| For ten transfers with people and notes | Per-row example | Wallet implementation |
| --- | ---: | ---: |
| Read the page | 1 | 1 |
| Look up people | 10 | [1 user query](../../backend/src/main/java/com/example/wallet/identity/adapter/out/persistence/JdbcUserRepository.java) |
| Look up transfer details | 10 | [1 transfer query](../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java) |
| Total for these three operations | 21 | **3** |

These counts describe the query structure. They exclude authentication, wallet lookup and other work. Empty ID sets skip their lookup. More rows still mean more data to read and format. To check for a regression, compare SQL statement counts for one and ten transfers with both kinds of data. A repeated lookup inside the row loop is a warning sign. See [history integration tests](../../backend/src/test/java/com/example/wallet/TransactionHistoryIntegrationTest.java) for the behavior of the endpoint.

## Redis and caching

Mali opens a past statement while Arun waits for a notification. If Redis is unreachable, the two screens can behave differently. First check [which features are enabled](concepts/redis-roles.md).

| Feature | When Redis is available and enabled | During an outage |
| --- | --- | --- |
| Closed-month reports | Instances reuse the same report for a wallet and month. | A failed lookup triggers a ledger read. Failed writes can make later requests repeat that work. |
| Wallet request limits | Instances consume tokens from a shared bucket. | A failed call uses a local bucket. After three consecutive failures by default, that instance pauses Redis calls for 30 seconds before a probe. |
| Notification request limits | Stream connections and other requests use separate shared budgets. | The first store failure starts a 30-second pause on the affected instance. Local limits still apply. |
| Live notifications | Redis carries a signal to other instances after the inbox commit. | Local pages can still receive the update. Other pages may need to reload the inbox because Pub/Sub has no replay. |

A report cache hit never authorizes a transfer. [Wallet locks](concepts/row-locks.md) protect spending decisions. For slow reports just after expiry or a broad clear, check for [overlapping cache misses](concepts/cache-stampede.md).

| Area | Concept guides |
| --- | --- |
| Configuration and keys | [Redis in the two services](concepts/redis-roles.md) · [Redis keys and wallet isolation](concepts/redis-keys.md) |
| Report reads | [Closed-month summaries](concepts/caching.md) · [Cache-aside reads](concepts/cache-aside.md) · [Time to live and expiration](concepts/cache-ttl.md) · [Cache stampede risk](concepts/cache-stampede.md) |
| Report updates and recovery | [Cache invalidation and refresh](concepts/cache-invalidation.md) · [Bulk eviction after a restore](concepts/cache-eviction.md) · [Cached object compatibility](concepts/cache-serialization.md) · [Database fallback](concepts/cache-fallback.md) |
| Shared request budgets | [Rate limiting and HTTP 429](concepts/rate-limiting.md) · [Token buckets](concepts/token-bucket.md) · [Distributed request budgets](concepts/distributed-rate-limiting.md) · [Atomic Lua scripts and bucket expiry](concepts/redis-lua.md) |
| Limiter failures | [Redis circuit breaker](concepts/circuit-breaker.md) · [Per-instance fallback during a Redis outage](concepts/rate-limit-fallback.md) · [Notification request limits](concepts/notification-limits.md) |
| Live updates and monitoring | [Redis Pub/Sub](concepts/redis.md) · [After-commit broadcasting and duplicate suppression](concepts/pubsub-delivery.md) · [Pub/Sub reconnects and missed updates](concepts/pubsub-recovery.md) · [Redis memory pressure and eviction](concepts/redis-monitoring.md) |

## After the payment

**Explore the code** · [Docker Compose networking](concepts/docker-compose.md) · [Transactional outbox](concepts/outbox.md) · [Kafka events and consumer groups](concepts/kafka.md) · [Consumer deduplication](concepts/deduplication.md) · [Redis Pub/Sub](concepts/redis.md) · [Server-Sent Events](concepts/sse.md)

**Why can Mali have a receipt while Arun is still waiting?** The payment and the instruction to announce it are saved together. Delivery happens separately. This lets the payment finish while a messaging component is temporarily unavailable.

![Angular, backend, databases, message delivery and monitoring services](../architecture/system-overview.svg)

1. **PostgreSQL** stores an event called `wallet.transfer.completed` in the outbox, a table of messages awaiting delivery. A rolled-back payment leaves no committed message.
2. By default, the [outbox publisher](../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) sends pending events to **Kafka** and marks confirmed messages as published. A crash after delivery but before marking can lead to another delivery. This is **at-least-once** delivery.
3. The [notification consumer](../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) checks the event ID for its consumer group and skips repeats. The service keeps its inbox in a separate PostgreSQL database.
4. After commit, [LiveUpdates](../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java) uses **Redis Pub/Sub** to reach connected service instances. **Server-Sent Events (SSE)** carry the update over an open connection to Arun's browser.

The payment key protects against repeated submissions by Mali. The event ID protects against repeated message delivery to a consumer. A delayed notification alone is no reason to submit a new payment.

[Follow both users in the sequence diagram](../architecture/transfer-sequence.svg) · [Event contracts](../events) · [Kafka integration tests](../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java) · [Local services](../../docker-compose.yml)

### Which publisher should I check?

| Question | Default application publisher | Debezium CDC overlay |
| --- | --- | --- |
| What starts delivery? | An after-commit signal or a scheduled poll | A committed insert selected by the V26 publication |
| What does `published_at` mean? | The publisher received confirmation and recorded it | The insert belongs to CDC. Kafka delivery can still be pending |
| What can cause a repeat? | A failure between broker confirmation and database commit | A restart before Kafka Connect saves the source position |
| Where do I look for a delay? | Pending rows, oldest pending age and publisher logs | Connector task status, slot activity and retained WAL |

Both paths can deliver a duplicate. Each consumer group records the event ID with its own database work. Check the [consumer lag](concepts/consumer-lag.md) and [dead-letter topics](concepts/dead-letter-topics.md) once the event reaches Kafka.

| Area | Concept guides |
| --- | --- |
| Events and contracts | [Event-driven architecture](concepts/event-driven-architecture.md) · [Kafka basics](concepts/kafka.md) · [Kafka consumer groups](concepts/kafka-consumer-groups.md) · [Record keys, event IDs and offsets](concepts/kafka-event-identity.md) · [Event schema evolution](concepts/event-schema-evolution.md) · [Contract tests](concepts/event-contracts.md) |
| Ordering and delivery | [Partitions and keys](concepts/kafka-partitions.md) · [Event ordering across topics](concepts/event-ordering.md) · [At-least-once delivery and partial failures](concepts/at-least-once.md) · [Consumer deduplication](concepts/deduplication.md) · [Eventual consistency and reporting](concepts/eventual-consistency.md) |
| Transactional outbox | [Transactional outbox](concepts/outbox.md) · [After-commit callbacks](concepts/transaction-callbacks.md) · [Publisher coordination](concepts/publisher-coordination.md) · [Event retention](concepts/event-retention.md) · [Trace propagation](concepts/trace-propagation.md) |
| Change data capture | [Change data capture with Debezium](concepts/change-data-capture.md) · [Outbox publication filters](concepts/outbox-routing.md) · [Logical replication slots and WAL lag](concepts/replication-slots.md) · [Kafka Connect and source offsets](concepts/kafka-connect.md) · [Debezium outbox event routing](concepts/debezium-event-router.md) |
| Failures and recovery | [Listener retries and fixed backoff](concepts/kafka-retries.md) · [Failure handling overview](concepts/dead-letter.md) · [Dead-letter topics and isolation](concepts/dead-letter-topics.md) · [Dead-letter inspection and replay](concepts/dead-letter-replay.md) |
| Kafka operations | [Brokers and KRaft](concepts/kafka-kraft.md) · [Replication](concepts/kafka-replication.md) · [Offsets and reassignment](concepts/kafka-offsets.md) · [Kafka consumer lag](concepts/consumer-lag.md) |

## Finding a delay

| Area | Concept guides |
| --- | --- |
| Metrics and dashboards | [Prometheus metrics](concepts/prometheus.md) · [Grafana dashboards and Explore](concepts/grafana.md) · [Micrometer counters and summaries](concepts/micrometer.md) · [Gauges and freshness](concepts/metric-gauges.md) · [Prometheus target discovery](concepts/prometheus-discovery.md) · [Infrastructure exporters](concepts/prometheus-exporters.md) · [HTTP histograms and p95 latency](concepts/http-histograms.md) |
| Logs and correlation | [Grafana Alloy log collection](concepts/alloy.md) · [Loki and request logs](concepts/loki.md) · [Structured logging with ECS](concepts/structured-logging.md) · [LogQL and label selection](concepts/logql.md) · [Log filtering and retention](concepts/log-retention.md) |
| Distributed tracing | [Jaeger and distributed tracing](concepts/jaeger.md) · [Request IDs and trace IDs](concepts/trace-correlation.md) · [Trace sampling and OTLP export](concepts/trace-export.md) · [Distributed tracing across the outbox and Kafka](concepts/trace-propagation.md) |
| Service levels and alerts | [Alert rules and Alertmanager](concepts/alertmanager.md) · [PromQL and recording rules](concepts/prometheus-recording-rules.md) · [Transfer service level objectives](concepts/transfer-slos.md) · [Error budgets and remaining allowance](concepts/error-budgets.md) · [Multi-window burn rate alerts](concepts/burn-rate.md) · [Alert inhibition and notification routing](concepts/alert-inhibition.md) · [Alert runbooks and coverage checks](concepts/alert-runbooks.md) |

**Arun still has no alert. Where should we look?** Start with the payment result. If it succeeded, follow the event from the outbox toward the browser. A metric shows how widespread the delay is. A log describes a specific event. A trace connects timed steps across services.

```mermaid
flowchart LR
    A["Apps and exporters"] -->|metrics| P["Prometheus"]
    L["Container logs"] --> C["Alloy"] --> K["Loki"]
    S["Application spans"] --> J["Jaeger"]
    P --> G["Grafana"]
    K --> G
    J --> G
    P -->|firing alerts| H["Alertmanager"]
```

| Question | What to inspect | What it tells you |
| --- | --- | --- |
| Are messages waiting for the application publisher? | In Grafana, query Prometheus for `wallet_outbox_oldest_pending_age_seconds` and `wallet_outbox_pending`. | A rising age suggests a publishing delay. [OutboxPublisherLagging](../observability/runbook.md#outboxpublisherlagging) fires when the oldest pending age stays above 60 seconds for two minutes. |
| Is CDC falling behind? | Check [slot activity](../observability/runbook.md#outboxslotinactive) and [WAL lag](../observability/runbook.md#outboxslotlagging) with the CDC and monitoring overlays. | CDC rows already have a publication timestamp. Pending-row metrics cannot tell whether the connector has caught up. |
| Did this request report a problem? | In Grafana Explore, select Loki and use the query below with the request ID. | Alloy collects logs. The matching backend entries narrow the investigation to this request. |
| Where did this particular payment spend time? | On a log with a `traceId`, choose **Open in Jaeger**. Inspect the available request, outbox and consumer spans. | A span is a timed operation. A gap before publication suggests a different cause from a slow HTTP request. Missing spans alone cannot prove a step failed. |
| Was the event published but the inbox is late? | Check [Kafka consumer lag](../observability/runbook.md#kafkaconsumerlaghigh) and notification service logs. | Lag measures how far consumers trail the stream. If the inbox already contains the item, inspect live delivery and the browser connection. |

```logql
{service="backend"} | json | requestId="replace-with-request-id"
```

Use request and trace IDs for investigation. Keep credentials, tokens and one-time codes out of queries and shared screenshots.

For a local walkthrough, start with [monitoring setup and sample queries](../observability/p0.md), then [trace verification and exporters](../observability/p1.md). The [monitoring overlay](../../docker-compose.monitoring.yml) adds database, Kafka and Redis exporters. The [alert rules](../../infra/prometheus/alerts.yml) define when to notify, and the [runbook](../observability/runbook.md) explains how to investigate.

## Spring Boot backend

Follow Mali’s transfer through three possible outcomes.

- **Too many requests.** The [security filter chain](concepts/security-filter-chain.md) can return 429 before the controller runs.
- **Two recipients.** [Bean Validation](concepts/bean-validation.md) rejects an ambiguous destination. [Controller advice](concepts/exception-handling.md) turns the validation failure into a response the form can use.
- **Successful payment.** The [ledger joins the transfer transaction](concepts/transaction-propagation.md). In application publisher mode, a [completion callback](concepts/transaction-callbacks.md) can wake the publisher after commit. The receipt can arrive before the notification.

| Area | Concept guides |
| --- | --- |
| Startup and wiring | [Spring Boot startup and component scanning](concepts/spring-boot.md) · [Spring constructor injection](concepts/spring-dependency-injection.md) · [Bean factories and configuration](concepts/spring-beans.md) · [Bean lifecycle and shutdown](concepts/bean-lifecycle.md) · [Typed configuration properties](concepts/spring-properties.md) · [Conditional beans](concepts/conditional-beans.md) · [Profiles and startup runners](concepts/spring-profiles.md) |
| Requests and errors | [Servlet filters and request context](concepts/servlet-filters.md) · [Security filter ordering](concepts/security-filter-chain.md) · [Spring MVC request mapping](concepts/spring-mvc.md) · [Jakarta Bean Validation](concepts/bean-validation.md) · [Controller advice and exception handling](concepts/exception-handling.md) |
| Method calls and transactions | [Aspect-oriented programming with Spring AOP](concepts/spring-aop.md) · [Spring proxies and self-invocation](concepts/spring-proxies.md) · [Transaction propagation](concepts/transaction-propagation.md) · [Rollback rules and failed logins](concepts/transaction-rollback.md) |
| Background work | [Transaction completion callbacks](concepts/transaction-callbacks.md) · [Scheduled polling and worker coordination](concepts/spring-scheduling.md) |

## Angular frontend

Suppose Mali opens `/th/history` on her phone while signed out. The [Thai build](concepts/angular-i18n.md) supplies the translated text. A [guard](concepts/route-guards.md) redirects her to login, where [validation](concepts/form-validation.md) explains missing fields. After she signs in and opens History, the [same transactions](concepts/responsive-history.md) appear as cards on a phone and rows on a desktop.

| Area | Concept guides |
| --- | --- |
| Angular startup and routing | [Standalone components and bootstrap](concepts/angular-bootstrap.md) · [Nested routes and router outlets](concepts/angular-routing.md) · [Lazy routes and dynamic imports](concepts/lazy-loading.md) · [Functional route guards](concepts/route-guards.md) · [Route parameters as component inputs](concepts/route-inputs.md) · [Route-scoped dependency injection](concepts/route-providers.md) · [Component lifecycle and cleanup](concepts/lifecycle.md) |
| Forms and component communication | [Reactive Forms and typed controls](concepts/reactive-forms.md) · [Validation and submission state](concepts/form-validation.md) · [Form changes and silent restoration](concepts/form-events.md) · [In-memory transfer drafts](concepts/transfer-draft.md) · [Signal inputs, outputs and two-way binding](concepts/component-bindings.md) · [Structural directives and effects](concepts/role-directive.md) |
| Angular HTTP data access | [HttpClient query parameters](concepts/http-client.md) · [Sharing HTTP results with shareReplay](concepts/observable-sharing.md) |
| HTTP and error handling | [HttpClient interceptor order](concepts/http-interceptors.md) · [HTTP error reporting and connectivity](concepts/http-errors.md) · [Mapping HTTP failures with Either](concepts/either.md) · [Authenticated SSE in the browser](concepts/angular-stream-client.md) · [Lazy chunk failures and global errors](concepts/chunk-recovery.md) |
| RxJS and reactive state | [RxJS Observables and recipient search](concepts/rxjs.md) · [Converting Observables to Signals](concepts/rxjs-interop.md) · [Subscription cleanup with takeUntilDestroyed](concepts/subscription-cleanup.md) · [Bounded polling with RxJS](concepts/rxjs-polling.md) · [RxJS marble tests and virtual time](concepts/marble-tests.md) · [NgRx DevTools and state masking](concepts/ngrx-devtools.md) |
| Localization and presentation | [Angular i18n and localized builds](concepts/angular-i18n.md) · [Translation extraction and XLIFF checks](concepts/translation-workflow.md) · [Language selection and URL handling](concepts/language-switching.md) · [Custom pipes and THB formatting](concepts/currency-pipe.md) |
| Responsive design and accessibility | [Responsive navigation with Tailwind](concepts/responsive-layout.md) · [Responsive tables and transaction cards](concepts/responsive-history.md) · [Template control flow and loading states](concepts/template-control-flow.md) · [Accessible autocomplete and keyboard input](concepts/combobox.md) |

## Database and infrastructure

A browser request reaches nginx, which forwards the payment to a backend instance. That instance borrows a PostgreSQL connection. Once the transfer commits, a publisher can send the stored event to Kafka. A delayed inbox update and a missing database row call for different investigations.

| Area | Concept guides |
| --- | --- |
| Schema and migrations | [Flyway versioned migrations](concepts/flyway.md) · [Java data migrations](concepts/java-migrations.md) · [PostgreSQL schemas by module](concepts/schema-ownership.md) · [Separate notification database](concepts/database-per-service.md) · [Schema compatibility during upgrades](concepts/migration-compatibility.md) |
| PostgreSQL queries and connections | [Primary keys, foreign keys and constraints](concepts/relational-constraints.md) · [Composite indexes for transaction history](concepts/indexing.md) · [Partial indexes and pending work](concepts/partial-indexes.md) · [JdbcClient and bound SQL parameters](concepts/jdbc.md) · [JSONB and relational event metadata](concepts/jsonb.md) · [PostgreSQL upserts for daily summaries](concepts/upserts.md) · [HikariCP connection pooling](concepts/connection-pooling.md) · [Database timeouts and retryable failures](concepts/database-timeouts.md) |
| Docker and runtime operations | [Docker multi-stage builds](concepts/docker-images.md) · [Compose profiles and overlays](concepts/compose-profiles.md) · [Docker volumes and database isolation](concepts/docker-volumes.md) · [Startup, readiness and liveness](concepts/health-checks.md) · [Rolling updates and graceful shutdown](concepts/rolling-updates.md) · [GitOps with Argo CD](concepts/gitops.md) · [Canary releases](concepts/canary-release.md) |
| nginx and browser delivery | [nginx reverse proxy](concepts/nginx-proxy.md) · [Service discovery and load balancing](concepts/nginx-balancing.md) · [Proxying Server-Sent Events](concepts/nginx-streaming.md) · [SPA fallback and browser caching](concepts/spa-routing.md) |
| Kafka operations | [Kafka brokers and KRaft controllers](concepts/kafka-kraft.md) · [Kafka partitions, keys and ordering](concepts/kafka-partitions.md) · [Kafka replication and in-sync replicas](concepts/kafka-replication.md) · [Consumer offsets and reassignment](concepts/kafka-offsets.md) · [Outbox publisher coordination](concepts/publisher-coordination.md) · [Event retention and bounded cleanup](concepts/event-retention.md) |
| Backup and recovery | [Logical backups with pg_dump](concepts/logical-backups.md) · [Scratch restores and consistency checks](concepts/restore-validation.md) · [Write-ahead logs and archiving](concepts/wal-archiving.md) · [Physical base backups and retention](concepts/base-backups.md) · [Point-in-time recovery](concepts/pitr.md) |

### Choosing a local setup

| Goal | Compose configuration | What changes |
| --- | --- | --- |
| Run the applications from an IDE | [Base file](../../docker-compose.yml) | Two PostgreSQL services, one Kafka broker and Redis |
| Run the complete app in containers | Base file with profile `app` | Adds both Java services and nginx serving Angular on host port 8088 |
| Inspect infrastructure metrics | [Monitoring overlay](../../docker-compose.monitoring.yml) with profile `observability` | Adds exporters and database monitoring setup alongside the base monitoring services |
| Study broker failover | [Cluster overlay](../../docker-compose.kafka-cluster.yml) with profile `app` | Uses three broker/controller nodes and Docker-only broker addresses |
| Recover an earlier wallet state | [PITR overlay](../../docker-compose.pitr.yml) | Enables wallet WAL archiving. Base backups still need to be taken. |

The overlays extend the base file. To inspect an example without starting containers, run `docker compose -f docker-compose.yml -f docker-compose.pitr.yml config --services` from the repository root.

### Recovery choices

| Question | Evidence needed | Scope |
| --- | --- | --- |
| Can I load the last dump? | [Logical dump](concepts/logical-backups.md), checksum if available and [scratch validation](concepts/restore-validation.md) | One database at the dump snapshot. Back up and test the notification database separately. |
| Can I inspect the moment before an error? | A completed [physical base backup](concepts/base-backups.md) before the target and uninterrupted [WAL](concepts/wal-archiving.md) through it | [PITR](concepts/pitr.md) creates a separate wallet database copy. It does not rewind Kafka, the inbox or application keys. |
| Can I recover from loss of the computer? | Independent copies of the data and access to the right encryption keys | The local archive and Docker volumes alone share the host failure domain. |

**PowerShell 7 on Windows.** The current [archive lookup](../../scripts/pitr-restore.ps1#L53-L58) passes a quoted Docker template. With PowerShell 7.7.0 and default native argument handling, Docker rejected the template before replay began. The following invocation scopes legacy argument handling to this script block. Use a timestamp in the actual archive window with an explicit time zone. This starts a separate recovery container and requests a WAL switch on the source.

```powershell
& {
    $PSNativeCommandArgumentPassing = 'Legacy'
    .\scripts\pitr-restore.ps1 -At '2026-12-23 10:29:59+07'
}
```

**What the drill verified.** An isolated PostgreSQL 18 fixture had one transfer marker in its base backup. A second marker was written before the target and a third after it. Recovery returned exactly two markers and zero ledger mismatches. This tested the scripts with synthetic data. The [application restore test](concepts/restore-tests.md) separately checks a migrated database. Neither exercise demonstrates recovery of the entire distributed system.

## Testing and continuous integration

A developer changes the daily transfer limit. A unit test checks the exact last satang, a database test checks competing payments, and PIT asks whether a change in the comparison would be detected. Each check provides different evidence.

| Area | Concept guides |
| --- | --- |
| Java testing | [JUnit and boundary tests](concepts/junit.md) · [Mockito and repository doubles](concepts/mockito.md) · [Testcontainers and Spring service connections](concepts/testcontainers.md) · [Spring Boot and MockMvc integration tests](concepts/mockmvc.md) · [Coordinated concurrency tests](concepts/concurrency-tests.md) · [Failure injection and recovery](concepts/chaos-testing.md) · [Backup and restore drills](concepts/restore-tests.md) |
| Architecture and contracts | [ArchUnit dependency rules](concepts/archunit.md) · [SQL table ownership tests](concepts/table-ownership.md) · [Angular architecture lint rules](concepts/eslint-boundaries.md) · [OpenAPI snapshots and TypeScript contracts](concepts/openapi-tests.md) · [Kafka event contract tests](concepts/event-contracts.md) |
| Browser and performance testing | [Angular TestBed and Vitest](concepts/vitest.md) · [Playwright browser tests](concepts/playwright.md) · [Automated accessibility checks with axe](concepts/accessibility-tests.md) · [k6 load testing](concepts/k6.md) |
| Quality and coverage | [Formatting and static checks](concepts/style-checks.md) · [JaCoCo and LCOV coverage](concepts/coverage.md) · [PIT mutation testing](concepts/mutation-testing.md) · [SonarQube Cloud and quality gates](concepts/sonarqube.md) · [Angular production build budgets](concepts/bundle-budgets.md) |
| Continuous integration | [GitHub Actions and path filters](concepts/github-actions.md) · [Build jobs and dependency caches](concepts/ci-builds.md) · [CI reports and failure artifacts](concepts/ci-artifacts.md) · [Temporary environments and delivery scope](concepts/ci-delivery.md) · [Local verification with PowerShell](concepts/local-verification.md) · [Testing workflows and alert rules](concepts/monitoring-tests.md) |
| Security checks | [Dependabot and npm audit](concepts/dependency-updates.md) · [Trivy repository and image scanning](concepts/trivy.md) · [OWASP Dependency-Check](concepts/dependency-check.md) · [OWASP ZAP baseline and runtime checks](concepts/zap-baseline.md) |

### Which workflow should I look for?

| Workflow | When it runs | Evidence to inspect |
| --- | --- | --- |
| [Backend CI](../../.github/workflows/backend-ci.yml) | Matching backend, event, OpenAPI or workflow changes | Java checks, tests, JaCoCo and the PIT report |
| [Notification service CI](../../.github/workflows/notification-ci.yml) | Matching service, event, notification OpenAPI or workflow changes | Service tests, contract checks and JaCoCo |
| [Frontend CI](../../.github/workflows/frontend-ci.yml) | Frontend, backend OpenAPI snapshot or workflow changes | Lint, format, API compatibility, Vitest and production build |
| [E2E](../../.github/workflows/e2e.yml) | Application, main Compose file or E2E workflow changes | Chromium tests, failure report and container logs |
| [Security](../../.github/workflows/security.yml) | Pull requests, eligible pushes, weekly schedule and manual dispatch | Workflow and monitoring checks, package and image checks, ZAP reports. Dependency-Check runs only on schedule or manual dispatch. |
| [SonarQube Cloud](../../.github/workflows/sonar.yml) | Pushes to main and selected pull request events, conditional on repository variables | Scan output and the separate Cloud quality gate for the analyzed revision |

The first four workflows apply path filters to pull requests and to pushes on `main` and `refactor/**`. Security uses those push branches without a path filter. This table describes the checked-in configuration. It cannot confirm live branch protections, successful uploads or current scan findings.

The E2E and security stacks run temporarily on CI runners. These six workflows contain no staging or production release job. See [local verification](concepts/local-verification.md) for the Windows checks and [delivery scope](concepts/ci-delivery.md) for the runner lifecycle.
