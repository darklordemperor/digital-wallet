# Flyway versioned migrations

**English** · [ภาษาไทย](../../th/concepts/flyway.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Schema and migrations

## How does a new wallet database reach the same schema as an upgraded one?

The application keeps an ordered history of database changes. A fresh installation needs the whole sequence. An existing installation uses its Flyway history to identify pending versions. The backend currently reaches V24, including a Java migration at V19.

```mermaid
flowchart TD
    N0["Spring starts"] --> N1["Read migrations and database history"] --> N2["Check applied versions"] --> N3["Apply pending changes"] --> N4["Record successful versions"]
```

## How the wallet implements it

[application.yml · L19–23](../../../backend/src/main/resources/application.yml#L19-L23)

```yaml
flyway:
  enabled: true
  locations: classpath:db/migration
  # Migrations share the pool, so they get the same timeouts. A long migration should start with
  # SET LOCAL statement_timeout = ... (transaction-scoped, never leaks into pooled connections).
```

Spring enables Flyway and points it at the migration directory. The backend keeps its history in public. The notification service has [separate configuration](../../../notification-service/src/main/resources/application.yml#L16-L17) and a separate history, even though both projects have a V1.

[V22__refresh_token_replacement.sql · L1–4](../../../backend/src/main/resources/db/migration/V22__refresh_token_replacement.sql#L1-L4)

```sql
-- Which token took over when this one was rotated. A page reload can cancel a refresh after the server rotated the
-- token but before the browser stored the new cookie; following this link for a few seconds keeps that user signed in.
-- NULL for tokens ended by sign-out, a password change or theft detection.
ALTER TABLE identity.refresh_tokens ADD COLUMN replaced_by UUID;
```

V22 adds a nullable replacement link to refresh tokens. Existing rows can remain without a successor. Adding a new version preserves the record of how older databases reached their current state.

## What to check

Compare [the SQL directory](../../../backend/src/main/resources/db/migration) with [the V19 implementation](java-migrations.md). For a future change, add a new version and check both an empty database and an upgrade from an older version.

---

Previous · [OWASP ZAP baseline and runtime checks](zap-baseline.md) · Next · [Java data migrations](java-migrations.md)
