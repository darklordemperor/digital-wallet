# PostgreSQL schemas by module

**English** · [ภาษาไทย](../../th/concepts/schema-ownership.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Schema and migrations

## Why does a balance query say ledger.wallets?

A schema is a namespace inside a database. The wallet backend keeps several modules in one PostgreSQL database and uses schema names to show who owns each table. A transfer can still update the ledger and write an outbox event in one transaction.

```mermaid
flowchart TD
    N0["Backend database"] --> N1["ledger schema"] --> N2["Wallets and entries"]
    N0 --> N3["identity schema"] --> N4["Users and refresh tokens"]
    N0 --> N5["shared schema"] --> N6["Outbox and processed events"]
```

## How the wallet implements it

[V20__schema_per_module.sql · L7–21](../../../backend/src/main/resources/db/migration/V20__schema_per_module.sql#L7-L21)

```sql
CREATE SCHEMA shared;
ALTER TABLE public.outbox_events SET SCHEMA shared;
ALTER TABLE public.processed_events SET SCHEMA shared;

CREATE SCHEMA audit;
ALTER TABLE public.audit_logs SET SCHEMA audit;
ALTER FUNCTION public.audit_logs_guard() SET SCHEMA audit;

CREATE SCHEMA ledger;
ALTER TABLE public.wallets SET SCHEMA ledger;
ALTER TABLE public.ledger_entries SET SCHEMA ledger;

CREATE SCHEMA identity;
ALTER TABLE public.users SET SCHEMA identity;
ALTER TABLE public.refresh_tokens SET SCHEMA identity;
```

V20 moves existing tables from public. Their data and constraints move with them. The Flyway history and Spring Batch metadata remain in public. The current schema-qualified SQL therefore looks different from the original V1 table definitions.

[FlywaySchemaMigrationTest.java · L24–41](../../../backend/src/test/java/com/example/wallet/FlywaySchemaMigrationTest.java#L24-L41)

```java
void everyModuleShouldHaveItsTablesInItsOwnSchema() {
    Map<String, Set<String>> tables = new HashMap<>();
    jdbcClient
            // Without the monthly partitions: they belong to their parent table.
            .sql("SELECT n.nspname, c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace"
                    + " WHERE c.relkind IN ('r', 'p') AND NOT c.relispartition"
                    + " AND n.nspname NOT IN ('pg_catalog', 'information_schema', 'public')"
                    + " AND n.nspname NOT LIKE 'pg_toast%' AND n.nspname NOT LIKE 'pg_temp%'")
            .query((rs, rowNum) -> tables.computeIfAbsent(rs.getString(1), key -> new HashSet<>())
                    .add(rs.getString(2)))
            .list();

    // Still here for the notification service, which adopts them with their rows.
    assertThat(tables)
            .as("V23 drops the empty tables of the notification service")
            .doesNotContainKey("notification");
    assertThat(tables).isEqualTo(TableOwnershipTest.OWNED_TABLES);
}
```

This integration test reads the actual PostgreSQL catalog after migration and compares the result to the declared ownership map. The clean installation is expected to have no notification schema in the backend database.

## What to check

Compare this catalog check with [SQL ownership tests](table-ownership.md). The schema tells us where the table lives. The ownership rules check which Java modules reference it.

---

Previous · [Java data migrations](java-migrations.md) · Next · [Separate notification database](database-per-service.md)
