# HikariCP connection pooling

**English** · [ภาษาไทย](../../th/concepts/connection-pooling.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## Why might a request wait before any SQL starts?

Opening a database connection for each operation costs time. A connection pool keeps a set of reusable connections. An operation borrows one and returns it when its work completes. A slow transaction keeps its connection occupied while other callers wait.

```mermaid
flowchart TD
    N0["Incoming request"] --> N1["Borrow from pool"]
    N1 --> N2["Available"] --> N3["Run transaction"] --> N4["Return connection"]
    N1 --> N5["Pool busy"] --> N6["Wait up to acquisition limit"] --> N7["Timeout if still busy"]
```

## How the wallet implements it

[application.yml · L8–15](../../../backend/src/main/resources/application.yml#L8-L15)

```yaml
hikari:
  # Fail fast when the pool is exhausted or Postgres is down (-> 503 SERVICE_UNAVAILABLE), instead of 30 s.
  connection-timeout: ${DB_CONNECTION_TIMEOUT_MS:3000}
  validation-timeout: 1000
  data-source-properties:
    # Client-side guard for a silent network (packets dropped, no RST): without it a query waits forever.
    # Kept above statement_timeout so the server-side timeout (-> DATABASE_BUSY) normally fires first.
    socketTimeout: ${DB_SOCKET_TIMEOUT_SECONDS:35}
```

The backend defaults to a three-second wait for a connection, with a one-second validation timeout. Its YAML does not specify a maximum pool size. Check effective runtime settings before estimating backend capacity. The socket setting uses seconds, unlike the acquisition timeout in milliseconds.

[application.yml · L9–15](../../../notification-service/src/main/resources/application.yml#L9-L15)

```yaml
hikari:
  maximum-pool-size: 5
  connection-timeout: 3000
  validation-timeout: 1000
  data-source-properties:
    socketTimeout: 35
  connection-init-sql: "SET statement_timeout = '30s'; SET lock_timeout = '5s'"
```

The notification service explicitly caps each instance at five connections. Three instances could therefore use up to fifteen pooled connections to the notification database. Other processes and maintenance connections have their own budgets.

## What to check

Inspect [the PostgreSQL monitoring rules](../../../infra/prometheus/monitoring/dependencies.rules.yml) and compare active connections with database limits. Increasing the number of application replicas also increases potential connection demand.

---

Previous · [PostgreSQL upserts for daily summaries](upserts.md) · Next · [Database timeouts and retryable failures](database-timeouts.md)
