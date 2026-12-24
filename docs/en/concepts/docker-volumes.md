# Docker volumes and database isolation

**English** · [ภาษาไทย](../../th/concepts/docker-volumes.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Docker and runtime operations

## Does replacing the application container erase the wallet?

PostgreSQL stores its files outside the Java container. Compose attaches separate named volumes to the two PostgreSQL containers. Reusing the same volume preserves its data across container replacements. An independent backup is still needed if that volume is damaged or removed.

```mermaid
flowchart TD
    N0["Wallet database"] --> N1["postgres_data"]
    N2["Notification database"] --> N3["notification_postgres_data"]
    N4["New wallet database container"] --> N1
```

## How the wallet implements it

[docker-compose.yml · L9–17](../../../docker-compose.yml#L9-L17)

```yaml
ports:
  - "5439:5432"
volumes:
  - postgres_data:/var/lib/postgresql
healthcheck:
  test: ["CMD-SHELL", "pg_isready -U wallet -d wallet"]
  interval: 5s
  timeout: 5s
  retries: 10
```

The host reaches the wallet database on port 5439. The volume attaches at the PostgreSQL 18 parent directory. The readiness command checks whether PostgreSQL accepts connections. It does not validate balances or migrations.

[docker-compose.yml · L27–35](../../../docker-compose.yml#L27-L35)

```yaml
ports:
  - "${NOTIFICATION_DB_PORT:-5441}:5432"
volumes:
  - notification_postgres_data:/var/lib/postgresql
healthcheck:
  test: ["CMD-SHELL", "pg_isready -U notification -d notification"]
  interval: 5s
  timeout: 5s
  retries: 10
```

The notification database listens on the same internal port but uses a different host binding, 5441 by default. Its volume is independent. Restoring the first volume does not restore the second.

## What to check

Use `docker compose config --volumes` to inspect declared names. The [E2E cleanup](../../../.github/workflows/e2e.yml#L92-L94) removes its disposable volumes. Keep that cleanup separate from development databases. See [logical backups](logical-backups.md) for a portable copy.

---

Previous · [Compose profiles and overlays](compose-profiles.md) · Next · [Startup, readiness and liveness](health-checks.md)
