# NgRx Entity

**English** · [ภาษาไทย](../../th/concepts/ngrx-entity.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Angular

## What happens when two pages contain the same transaction?

A payment has one identity even if it arrives in two responses. The entity adapter keeps a collection indexed by ID and an ordered sequence of IDs for display.

```mermaid
flowchart TD
    N0["Page one A and B"] --> N1["Store A and B"]
    N2["Page two B and C"] --> N3["Upsert by ID"]
    N1 --> N3 --> N4["Display A B C once"]
```

## How the wallet implements it

[history.reducer.ts · L8–11](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L8-L11)

```typescript
/** Entities by id: a row that appears on two pages (new rows arrived in between) is stored once. */
export const historyAdapter = createEntityAdapter<TransactionEntity>({
  sortComparer: (a, b) => b.createdAt.localeCompare(a.createdAt) || b.id.localeCompare(a.id),
});
```

The comparator orders timestamps newest first and uses the ID as a tie breaker. Identity answers whether two items represent the same transaction. Sorting answers where each belongs.

[history.reducer.ts · L52–60](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L52-L60)

```typescript
on(HistoryActions.pageLoaded, (state, action) => {
  if (action.userId !== state.userId || action.filtersKey !== filtersKey(state.filters)) {
    return state; // answer for another account or an older filter set
  }
  const next = { ...state, nextCursor: action.nextCursor, loading: false };
  return action.append
    ? historyAdapter.upsertMany(action.items, next)
    : historyAdapter.setAll(action.items, next);
}),
```

The guard rejects results for another account or filter. A fresh search replaces the collection with `setAll`. Later pages use `upsertMany`, which can update B and add C in the same operation.

## What to check

Imagine the second response includes B with an updated description. Expect three unique IDs and the newer B data. The [rendering guide](list-tracking.md) explains why reusing a row on screen is a separate concern.

---

Previous · [NgRx Effects and RxJS](ngrx-effects.md) · Next · [OnPush rendering](onpush.md)
