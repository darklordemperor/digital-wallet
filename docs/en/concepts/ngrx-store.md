# NgRx Store and reducers

**English** · [ภาษาไทย](../../th/concepts/ngrx-store.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Angular

## How does History keep track of a search?

The row list, filters, loading state and next page marker must agree. NgRx keeps these related values in one feature state. A reducer describes how an action changes that state.

```mermaid
flowchart TD
    N0["History screen"] --> N1["Facade dispatches action"] --> N2["Reducer"] --> N3["History state"] --> N4["Selector"] --> N0
```

## How the wallet implements it

[history.facade.ts · L10–22](../../../frontend/src/app/features/history/data-access/history.facade.ts#L10-L22)

```typescript
readonly items = this.store.selectSignal(historyFeature.selectAll);
readonly loading = this.store.selectSignal(historyFeature.selectLoading);
readonly error = this.store.selectSignal(historyFeature.selectError);
readonly errorReported = this.store.selectSignal(historyFeature.selectErrorReported);
readonly hasMore = this.store.selectSignal(historyFeature.selectHasMore);

setFilters(filters: HistoryFilters): void {
  this.store.dispatch(HistoryActions.filtersChanged({ filters }));
}

loadMore(): void {
  this.store.dispatch(HistoryActions.nextPageRequested());
}
```

The facade offers commands like `setFilters` and exposes selectors as signals. A component can ask for another page without knowing how the cursor is stored.

[history.reducer.ts · L38–43](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L38-L43)

```typescript
on(SessionActions.userChanged, (state, { userId }) =>
  userId === state.userId ? state : { ...initialHistoryState, userId },
),
on(HistoryActions.filtersChanged, (state, { filters }) =>
  historyAdapter.removeAll({ ...state, filters, nextCursor: null, loading: true, error: null }),
),
```

An account change resets the collection when the user ID changes. Changing filters clears rows and the old cursor together. Otherwise a request for the next page could continue from the previous search.

## What to check

Start with a populated list, then change the filter. Before any new response arrives the reducer should already have an empty collection, a null cursor and loading enabled.

---

Previous · [Computed Signals](computed.md) · Next · [NgRx Effects and RxJS](ngrx-effects.md)
