# Digital Wallet (Full Stack Monorepo)

Portfolio full-stack project with simulated THB money, built to demonstrate **money correctness under concurrency**, Clean Architecture with ArchUnit enforcement, hand-written SQL via Spring `JdbcClient`, PostgreSQL 18, Transactional Outbox + Apache Kafka (KRaft), and an Angular 22 Signals UI styled with Tailwind CSS v4.

---

## Tech Stack
- **Backend (`backend/`)**: Java 21, Maven Wrapper (`mvnw`), Spring Boot `4.2.0`, Spring `JdbcClient` (no JPA), PostgreSQL 18 (`uuidv7()`, `TIMESTAMPTZ`, `NUMERIC(19,2)`, `JSONB`), Flyway (`V1__init.sql`, `V2__phase2_kafka.sql`), Spring Security (stateless JWT + rotated SHA-256 hashed refresh tokens), Jakarta Validation, Spring for Apache Kafka, springdoc-openapi Swagger UI (`dev` profile only).
- **Frontend (`frontend/`)**: Angular `22.3` (standalone components + Signals), Tailwind CSS v4 (Light Fintech Sapphire -> Ocean Teal theme), responsive layout (desktop sidebar + mobile bottom navigation), `proxy.conf.json`, Vitest, Playwright E2E, `angular-eslint`, Prettier.
- **Infrastructure & Quality**: Docker Compose (`postgres:18-alpine` + `apache/kafka:3.9.0` KRaft mode), Testcontainers, ArchUnit, Spotless (`palantirJavaFormat`), Checkstyle, JaCoCo, GitHub Actions CI (path-filtered `backend/`, `frontend/`, SonarQube Cloud), Dependabot.

---

## Repository Layout
```text
digital-wallet/
├── backend/src/main/java/com/example/wallet/
│   ├── domain/          # model, exception (plain Java, no Spring)
│   ├── application/     # usecase, port/out
│   ├── adapter/         # in/web, in/kafka, out/persistence, out/messaging
│   └── config/          # security, JWT, Kafka, OpenAPI, DevDataSeeder
├── frontend/src/app/
│   ├── core/            # auth (Signals), interceptor, guards, SSE stream, layout
│   └── features/        # auth, dashboard, transfer, history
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

---

## REST & SSE API Summary

All errors return RFC 9457 `ProblemDetail` (`application/problem+json`) with `code` and `requestId`.

| Method & Path | Auth | Notes |
|---|---|---|
| `POST /api/v1/auth/register` | Public | `201`, `409` — creates user + `THB` wallet + audit log |
| `POST /api/v1/auth/login` | Public | `200`, `401` — returns JWT + refresh token |
| `POST /api/v1/auth/refresh` | Public | `200`, `401` — rotates refresh token with `FOR UPDATE` lock |
| `GET /api/v1/wallets/me` | Bearer | `200`, `401` — authenticated user's wallet balance & status |
| `POST /api/v1/topups` | Bearer + `Idempotency-Key` | `201`, `400`, `409`, `422` — simulated THB top-up |
| `POST /api/v1/transfers` | Bearer + `Idempotency-Key` | `201`, `404`, `409`, `422` — peer transfer by recipient email |
| `GET /api/v1/transactions` | Bearer | `200` — `?from=&to=&type=&page=0&size=20` |
| `GET /api/v1/summaries/daily` | Bearer | `200` — `?days=7` daily transfer In/Out totals (Kafka-backed) |
| `GET /api/v1/notifications/stream` | Bearer | `text/event-stream` — live `transfer-received` SSE notifications |

Swagger UI (`dev` profile only): `http://localhost:8080/swagger-ui.html`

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
