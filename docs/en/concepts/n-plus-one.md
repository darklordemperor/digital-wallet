# N+1 queries and batch loading

**English** · [ภาษาไทย](../../th/concepts/n-plus-one.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## Why might ten payments take twenty-one queries?

One page query followed by one name lookup per row costs 1 + N queries. Fetching notes separately for each row adds another N. With ten transfers the illustrative total becomes 21. Network round trips can dominate even when each lookup is quick.

```mermaid
flowchart TD
    N0["Read one page"] --> N1["Collect distinct IDs"]
    N1 --> N2["One owner lookup"] --> N3["Map by ID"]
    N1 --> N4["One notes lookup"] --> N3
    N3 --> N5["Format in original order"]
```

## How the wallet implements it

[TransactionDescriber.java · L33–52](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/TransactionDescriber.java#L33-L52)

```java
public List<TransactionItem> describe(List<HistoryEntry> entries) {
    Set<UUID> userIds = entries.stream()
            .map(HistoryEntry::counterpartyUserId)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    Map<UUID, WalletOwner> owners = userIds.isEmpty() ? Map.of() : walletOwners.findOwners(userIds);
    // Ids are unique across all kinds of transfers (UUIDs), so one map is enough.
    Map<UUID, TransferNote> notes = new HashMap<>();
    for (TransferNotes source : transferNotes) {
        Set<UUID> ids = entries.stream()
                .map(HistoryEntry::entry)
                .filter(entry -> source.referenceTypes().contains(entry.referenceType()))
                .map(LedgerEntry::referenceId)
                .collect(Collectors.toSet());
        if (!ids.isEmpty()) {
            notes.putAll(source.findNotes(ids));
        }
    }
    return entries.stream().map(row -> describe(row, owners, notes)).toList();
}
```

The describer first collects unique user IDs, and the transfer IDs per kind of transfer. Each nonempty set gets one lookup. The final stream reads maps in memory, preserving the original order even when the database returns details in a different sequence.

[JdbcTransferRepository.java · L174–178](../../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java#L174-L178)

```java
public Map<UUID, TransferNote> findNotes(Collection<UUID> transferIds) {
    Map<UUID, TransferNote> notes = new HashMap<>();
    jdbcClient
            .sql("SELECT id, note, recipient_display FROM transfer.transfers WHERE id IN (:ids)")
            .param("ids", transferIds)
```

The notes repository binds a collection to the IN clause. A page with both types of detail needs three reads for the page and enrichment combined. This count excludes wallet resolution and authentication. Empty sets skip their lookup.

## What to check

Compare SQL counts for one and ten transfers with counterparties and notes. A repeated statement for each row indicates a regression. Batching still transfers more data as the page grows, so page size matters.

---

Previous · [Idempotency and safe retries](idempotency.md) · Next · [Cursor pagination](cursor-pagination.md)
