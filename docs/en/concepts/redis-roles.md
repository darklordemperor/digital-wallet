# Redis in the two services

**English** · [ภาษาไทย](../../th/concepts/redis-roles.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Redis configuration

## What does the wallet actually keep in Redis?

The backend reuses monthly reports and shares request budgets. The notification service shares its own budgets and broadcasts live updates to other instances. PostgreSQL holds balances, ledger entries and the durable notification inbox. Starting Redis alone does not switch every feature on.

```mermaid
flowchart TD
    N0["Backend"] --> N1["Report cache"]
    N0 --> N2["Wallet rate limits"]
    N3["Notification service"] --> N4["Notification rate limits"]
    N3 --> N5["Live channel"]
    N1 --> N6["Redis"]
    N2 --> N6
    N4 --> N6
    N5 --> N6
```

## How the wallet implements it

[docker-compose.yml · L147–157](../../../docker-compose.yml#L147-L157)

```yaml
# Shared rate-limit buckets, so all instances enforce the same budgets.
RATE_LIMIT_STORE: redis
# Only load tests turn the limits off.
RATE_LIMIT_ENABLED: ${RATE_LIMIT_ENABLED:-true}
# E2E runs (verify-all.ps1, e2e.yml) raise this; real deployments keep the default 10 logins/min per IP.
RATE_LIMIT_AUTH_PER_MINUTE: ${RATE_LIMIT_AUTH_PER_MINUTE:-10}
RATE_LIMIT_REFRESH_PER_MINUTE: ${RATE_LIMIT_REFRESH_PER_MINUTE:-60}
REDIS_HOST: redis
REDIS_HEALTH_ENABLED: "true"
# Monthly summary report cache shared through Redis (falls back to the database if Redis fails).
CACHE_STORE: redis
```

The Compose app profile selects Redis for both backend stores. With a host-run backend, [the report store](../../../backend/src/main/resources/application.yml#L170-L173) and [the limiter store](../../../backend/src/main/resources/application.yml#L180-L183) each default to memory. Changing one does not change the other.

[application.yml · L119–127](../../../notification-service/src/main/resources/application.yml#L119-L127)

```yaml
redis:
  # Needed with more than one instance: shares the request budgets and passes on
  # live updates. Off: this is the only instance.
  enabled: ${REDIS_ENABLED:false}
rate-limit:
  enabled: ${RATE_LIMIT_ENABLED:true}
  # Per user.
  requests-per-minute: 240
  stream-per-minute: 30
```

The notification service uses one switch for Redis subscriptions and shared request limits. Its own default is off. [Compose enables it](../../../docker-compose.yml#L196-L197) for the container. The notification service can run on its own with local limits and local live delivery.

## What to check

Before investigating a missing key, identify the service and the effective settings. Compare the [three outage paths](../concepts.md#redis-and-caching). A locally stored report can explain a cache hit even when no Redis key exists.

---

Previous · [Kafka consumer lag](consumer-lag.md) · Next · [Redis keys and wallet isolation](redis-keys.md)
