# Digital Wallet (Full Stack Monorepo)

Simulated digital wallet demonstrating concurrency-safe money movement with Clean Architecture, Spring `JdbcClient`, PostgreSQL 18, Flyway, Kafka (KRaft), and Angular Signals.

## Local Infrastructure
```bash
docker compose up -d
```
- PostgreSQL 18: `localhost:5439` (`wallet` / `wallet`, DB `wallet`)
- Apache Kafka (KRaft): `localhost:9092`

## Backend (`backend/`)
```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
./mvnw spotless:check checkstyle:check verify
```
Swagger UI (`dev` profile only): `http://localhost:8080/swagger-ui.html`

### Dev Mock Data (Auto-Seeded in `dev` Profile)
Running with `-Dspring-boot.run.profiles=dev` automatically seeds deterministic mock data once (idempotent): **20 users, 100 top-ups, 450 transfers (1,000 ledger entries across 30 days) + daily summaries**.
- Primary demo accounts (password: `DemoPass123!`):
  - `alice@wallet.demo` (~199 ledger rows)
  - `bob@wallet.demo` (~214 ledger rows)
  - `charlie@wallet.demo`
  - `admin@wallet.demo` (role `ADMIN`)
- To reset the database and re-seed fresh:
  ```bash
  docker compose down -v && docker compose up -d --wait
  ```

## Frontend (`frontend/`)
```bash
npm start
npm run lint
npm run format:check
npm test -- --watch=false
npm run e2e
```
