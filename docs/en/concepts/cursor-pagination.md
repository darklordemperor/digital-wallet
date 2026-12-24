# Cursor pagination

**English** · [ภาษาไทย](../../th/concepts/cursor-pagination.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## How does Load more avoid repeating an item after a new payment arrives?

An offset means skip a number of rows. A new payment at the top shifts every position. The feed instead remembers the last transaction it displayed, using its timestamp and ID as a bookmark.

```mermaid
flowchart TD
    N0["Ask for 10"] --> N1["Read up to 11"]
    N1 --> N2["At most 10"] --> N3["Return without cursor"]
    N1 --> N4["11 found"] --> N5["Display first 10"] --> N6["Bookmark row 10"] --> N7["Next page starts at 11"]
```

## How the wallet implements it

[GetTransactionHistoryUseCase.java · L63–71](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/GetTransactionHistoryUseCase.java#L63-L71)

```java
Wallet wallet = findWallet(userId);
List<HistoryEntry> rows =
        ledgerEntryRepository.findTransactionsBefore(wallet.id(), from, to, normalizedType, after, limit + 1);
if (rows.size() <= limit) {
    return new CursorPage<>(describer.describe(rows), null);
}
List<HistoryEntry> page = rows.subList(0, limit);
LedgerEntry last = page.get(limit - 1).entry();
return new CursorPage<>(describer.describe(page), new HistoryCursor(last.createdAt(), last.id()).encode());
```

The extra row answers whether another page exists. The cursor uses the last displayed row. Using the extra row as the bookmark would skip it on the next request.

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

The SQL compares a pair of values in the same order as the descending sort. When timestamps match, the unique ID breaks the tie. Newer items belong above the bookmark and appear on refresh.

## What to check

See [the feed integration test](../../../backend/src/test/java/com/example/wallet/TransactionHistoryIntegrationTest.java#L96). It walks pages while other rows arrive. This is a moving feed, so the cursor does not promise a frozen snapshot of every row.

---

Previous · [N+1 queries and batch loading](n-plus-one.md) · Next · [Docker Compose networking](docker-compose.md)
