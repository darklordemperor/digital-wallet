# Composite indexes for transaction history

**English** · [ภาษาไทย](../../th/concepts/indexing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## How can the app find the newest ten rows for one wallet?

Imagine a ledger containing years of entries for many customers. The History screen asks about one wallet and sometimes one transaction type. The index column order follows these filters and the order used to display results.

```mermaid
flowchart TD
    N0["Wallet ID"] --> N1["Choose history filter"]
    N1 --> N2["All types"] --> N3["Wallet and descending time and ID"]
    N1 --> N4["One type"] --> N5["Wallet and type and descending time and ID"]
    N3 --> N6["Page of rows"]
    N5 --> N6
```

## How the wallet implements it

[V1__init.sql · L94–99](../../../backend/src/main/resources/db/migration/V1__init.sql#L94-L99)

```sql
CREATE INDEX idx_ledger_entries_wallet_created
    ON ledger_entries (wallet_id, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_wallet_type_created
    ON ledger_entries (wallet_id, entry_type, created_at DESC, id DESC);
CREATE INDEX idx_ledger_entries_reference
    ON ledger_entries (reference_type, reference_id);
```

The first index starts with wallet ID and orders the matching entries by time and ID. The second puts entry type before the ordering columns. A third index serves a different question, finding entries for a referenced operation.

[JdbcLedgerEntryRepository.java · L142–148](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcLedgerEntryRepository.java#L142-L148)

```java
    // Row comparison matches the index order, so Postgres seeks instead of skipping OFFSET rows.
    where.append(" AND (le.created_at, le.id) < (:afterTs, :afterId)");
    params.put("afterTs", OffsetDateTime.ofInstant(after.createdAt(), ZoneOffset.UTC));
    params.put("afterId", after.id());
}
JdbcClient.StatementSpec spec =
        jdbcClient.sql(HISTORY_SELECT + where + " ORDER BY le.created_at DESC, le.id DESC LIMIT :limit");
```

The cursor comparison uses the same time and ID pair as the sort. When timestamps coincide, the ID gives a stable order. Matching an index gives the planner an option. The chosen plan still depends on the query, data and statistics.

## What to check

Compare [the optional type filter](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcLedgerEntryRepository.java#L198-L212) with both indexes. Use EXPLAIN on a representative development query before claiming a speed improvement. Extra indexes consume space and add work when inserting ledger entries.

---

Previous · [Primary keys, foreign keys and constraints](relational-constraints.md) · Next · [Partial indexes and pending work](partial-indexes.md)
