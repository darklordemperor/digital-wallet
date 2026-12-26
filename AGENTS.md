# AGENTS.md — Digital Wallet Monorepo

Canonical instructions for all AI agents working on this repository. Read `PROGRESS.md` before starting any task and update `PROGRESS.md` when completing a milestone.

## Communication & Working Style
- Explain in **Thai**; keep code identifiers, file paths, SQL, and technical terms in **English**.
- Be concise and direct. Provide real, runnable code — never pseudocode.
- Mark additions with inline comments rather than diff-style `+` prefixes when explaining edits.
- Present a short plan and wait for user approval before major scaffolding or cross-layer changes.

## Project Goal & Scope
- Portfolio project with simulated money (`THB` only).
- Primary focus: **money correctness under concurrency** using RESTful web services, `JdbcClient` (hand-written SQL, no JPA), PostgreSQL 18, Java 21, and Apache Kafka.
- Out of scope: real money, bank integration, multiple currencies, more microservices than `notification-service` (which exists to learn what an extraction takes).

## Tech Stack (Pinned)
- **Backend (`backend/`)**: Java 21, Maven Wrapper (`./mvnw` / `.\mvnw.cmd`), Spring Boot `4.2.0`, Spring `JdbcClient`, PostgreSQL 18 (`uuidv7()`, `TIMESTAMPTZ`, `NUMERIC(19,2)`, `JSONB`), Flyway, Spring Security (stateless JWT + rotated SHA-256 hashed refresh tokens), Jakarta Validation, Spring for Apache Kafka, `springdoc-openapi-starter-webmvc-ui:3.3.0` (enabled only in `dev` profile).
- **Frontend (`frontend/`)**: Angular `22.3` (standalone components + Signals), SCSS, `proxy.conf.json`, Vitest `5.1`, Playwright, `angular-eslint`, Prettier.
- **Infra**: `docker-compose.yml` with `postgres:18-alpine` and `apache/kafka:3.9.0` (KRaft mode, no ZooKeeper).
- **Quality & Tests**: JUnit 5, Testcontainers, ArchUnit, Spotless (`palantirJavaFormat`), Checkstyle, JaCoCo, GitHub Actions CI with path filters.

## Architecture Rules (Enforced by `ArchitectureTest` and `ModuleArchitectureTest`)
1. Clean Architecture inside each module of a single Maven module (`backend/pom.xml`), separated by package:
   - `<module>.domain` (`model`, `exception`): plain Java only — **no Spring**, no `application`, no `adapter`, no `config`.
   - `<module>.application` (`usecase`, `port.out`): depends only on `domain` and Spring (`@Service`, `@Transactional`) — **no `adapter` or `config`**.
   - `<module>.adapter` (`in.web`, `in.kafka`, `out.persistence`, `out.messaging`) & `config`: outermost layer.
2. Flow: `Controller -> UseCase -> port.out interface -> JDBC adapter -> PostgreSQL`.
3. No input-port interfaces; controllers call use cases directly. The exception is a module's `api` package (rule 7).
4. All domain exceptions extend `DomainException` (which extends `RuntimeException`) so Spring transactions roll back cleanly.
5. Never log passwords, raw JWTs, or raw refresh tokens. Store phone and account numbers only through `PersonalDataCipher`: `encrypt` for the value, `index` for lookups and unique constraints. Hashes that cover such a number must be keyed too.
6. All API errors return RFC 9457 `ProblemDetail` (`application/problem+json`) with `code` and `requestId`.
7. The backend is a **modular monolith** (one Maven module, one deployment, one database; only `notification-service/` runs outside it, rule 8). Each module is `com.example.wallet.<module>`; rules 1–6 apply inside it.
   - Modules: `shared` (outbox, events, metrics port, `AuthenticatedUser`, `RequestIdFilter`), `audit`, `ledger`, `identity`, `notification`, `recipient`, `payment`, `transfer`, `interbank`, `risk`, `scheduling`, `reporting`, `admin`. `config` is the composition root (security, rate limits, error responses): it may use every module, and no module may use it.
   - A module may use only the modules listed for it in `ModuleArchitectureTest.ALLOWED_DEPENDENCIES`, with no cycles.
   - Every table has one owner, listed in `TableOwnershipTest.OWNED_TABLES`, and only the owner may read or write it. It is in the PostgreSQL schema with the module's name, and every query names that schema (`ledger.wallets`). The one exception is `JdbcAdminQueryRepository`, a read model for the back office lists. When a lower module needs data from a higher one, it declares an interface in its own `api` and the higher module implements it (`MovementSource`, `TransferNotes`, `WalletOwners`).
   - Order, lowest first: `shared` → `audit` → `ledger` → `identity` → `notification`, `recipient` → `payment`, `transfer` → `interbank`, `scheduling`, `risk`, `reporting` → `admin`. A module may use only lower ones.
   - Every module except `shared` may be used only through its `api` package: plain interfaces, records and exceptions, implemented inside the module. An `api` may use other `api` packages and `shared`, never internal types. Add to it only what another module needs. To move money, call `LedgerPosting`; it changes the balance and writes the ledger entries together. `config` may also use their adapters and exceptions for wiring, but not their `application` layer.
   - Put every new class in a module. When moving a class, update the PIT class names in `backend/pom.xml`.
   - Kafka consumers read the event id with `shared.adapter.in.kafka.EventIds`, never from another module's consumer.
8. `notification-service/` is a separate Spring Boot application (port 8090) with the inbox, SSE and mock mailbox.
   - The two sides talk only through Kafka events; the one HTTP call is the service reading `/.well-known/jwks.json`. No shared library, no SQL on each other's tables. The backend's `notification` module only writes the requests to the outbox.
   - Every event has a JSON schema and an example in `docs/events/`. Change the schema first, keep it backward compatible, and keep the contract tests of both sides green (`KafkaEventContractTest`, `EventContractTest`).
   - The service has its own database (`notification-postgres`, port 5441) and Flyway history. Either application can start first.
   - Several instances may run. Keep no state in memory that another instance needs; live updates go through `LiveUpdates` (Redis Pub/Sub), after the commit.
   - `wallet.email.requested` can hold a one-time code: its content is encrypted (`MESSAGE_ENCRYPTION_KEY`, same key on both sides). Never log it.
   - Several backends may run too, and during a rolling update two versions at once. So a migration must also suit the previous version, scheduled work must tolerate a second instance, and only one instance publishes the outbox at a time (advisory lock).
   - Encrypted values name their key (`v2:<key id>:...`). A new encrypted column needs an `EncryptedColumn` entry in its module, or key replacement will skip it.
   - `ledger.ledger_entries` and `audit.audit_logs` are split by month. Queries should name a time range where they can, an update of one row should name its `created_at`, and a unique constraint there must contain `created_at`. Another table like that needs an entry in its module's `PartitionedTables`.
   - A new alert needs a section in `docs/observability/runbook.md` (`scripts/check-runbook.mjs` checks this).
   - Only the backend has `JWT_PRIVATE_KEY`. The service checks tokens with the public key.

## Frontend Architecture Rules (Enforced by the ESLint rule `architecture/boundaries`)
Full guide: [docs/frontend-architecture.md](./docs/frontend-architecture.md). Pattern follows the AIS Flutter modules (Entity, Repository, UseCase, Either, Adapter, injection).
1. Flow: `Component -> Facade (adapter, data-access/) -> UseCase (domain/usecases) -> Repository interface (domain/repositories) -> RepositoryImpl (data/repositories) -> core/api service -> REST`.
2. Layers in `frontend/src/app`: `domain/` imports only `domain` and no `@angular/*`; `data/` imports `data`, `domain`, `core`; `core/` imports `core`, `domain`; `shared/`, `layout/` and `features/<x>/` import `core`, `shared`, `domain` (a feature never imports another feature; nothing but the composition root imports `data/`).
3. Only `data/` (plus `core`, the composition root and spec files) may import `core/api`. UI code (features, shared, layout) uses domain entities, never `core/models` DTOs; the `auth` feature is the only exception (session and tokens are core infrastructure).
4. A new backend call: DTO in `core/models` + method in `core/api` -> entity in `domain/entities` -> repository method + `RepositoryImpl` and mapper -> one thin use case -> register it in `injection.ts` (admin area: `injection.admin.ts`) -> facade method. Repositories never error their Observable: they emit `Either<FailureEntity, Entity>`; facades unwrap with `foldOrThrow()`.
5. Containers own state; `ui/` components are presentational (`input()` / `model()` / `output()`, no service injection); screen rules live as pure functions in `features/<x>/domain/`.
6. Unit tests get the domain providers from `src/test-providers.ts` (angular.json `providersFile`); specs mock at the `core/api` boundary.

## Non-Negotiable Money & Transfer Rules
1. Money is always `NUMERIC(19,2)` / `BigDecimal` (normalized to scale 2). `wallets.balance >= 0`, amounts `> 0`.
2. Take the acting user/sender from the JWT (`@AuthenticationPrincipal AuthenticatedUser`), never from the request body. Reject self-transfer.
3. In one DB transaction, lock both wallets with `SELECT ... FROM wallets WHERE id IN (:id1, :id2) ORDER BY id ASC FOR NO KEY UPDATE` (PostgreSQL ascending UUID order prevents deadlocks). `NO KEY` keeps out other money moves, but not rows that only refer to a wallet; never use a weaker lock.
4. After locking, check `(from_wallet_id, idempotency_key)` (or `(wallet_id, idempotency_key)` for top-ups):
   - Same key + same canonical `request_hash` -> return original result without re-applying.
   - Same key + different `request_hash` -> throw `IdempotencyKeyConflictException` (`409 Conflict`).
5. Check balance and wallet `ACTIVE` status, update wallets, insert `transfers`, insert one `DEBIT` (`TRANSFER_OUT`) and one `CREDIT` (`TRANSFER_IN`) row in `ledger_entries`, insert `audit_logs`, and insert `outbox_events` (`wallet.transfer.completed`) — **all in the same DB transaction**.
6. Never call `KafkaTemplate.send()` inside the transfer transaction. A separate outbox publisher reads `outbox_events`.
7. Kafka delivery is at-least-once; consumers must deduplicate by `event_id`.

## Multi-Agent Coordination Rules
- **Check state first**: Read `PROGRESS.md` and `git status` before making edits.
- **Ownership boundaries**: When multiple agents work in parallel, split cleanly by boundary (e.g., Agent A owns `backend/`, Agent B owns `frontend/`, Agent C owns `e2e/` or CI/docs). Never have two agents edit the same file concurrently.
- **Schema changes**: Never modify an already-applied Flyway migration (`V1__init.sql`) once committed; add a new versioned migration (`V2__*.sql`, etc.).
- **API contract stability**: Keep request/response JSON shapes aligned with `PROGRESS.md` and Swagger/OpenAPI annotations. If a contract changes, update backend DTOs, tests, frontend models, and `PROGRESS.md` together.
- **Definition of Done before handoff**:
  - Backend: `.\mvnw.cmd spotless:apply checkstyle:check verify` (Windows) or `./mvnw spotless:apply checkstyle:check verify` (Linux/macOS) must exit 0 with all ArchUnit and Testcontainers tests passing. Run the same command in `notification-service/` when it or `docs/events/` changes.
  - Frontend: `npm run lint` (includes `architecture/boundaries`), `npm run format:check`, `npm run api:check`, `npm test -- --watch=false`, and `npm run build` must exit 0; after changing i18n markers also `npm run i18n:th`.
  - Update `PROGRESS.md` with newly completed items and latest verification results.
