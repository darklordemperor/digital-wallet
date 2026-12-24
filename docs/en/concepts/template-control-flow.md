# Template control flow and loading states

**English** · [ภาษาไทย](../../th/concepts/template-control-flow.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Responsive design and accessibility

## Why do the existing rows disappear briefly during Load more?

Angular’s built-in control flow chooses which block exists. The History screen gives the loading block priority over the empty and results blocks. When a request stays in progress through a render, that choice temporarily removes the list even though its data is still in the store.

```mermaid
flowchart TD
    N0["Load more with cursor"] --> N1["Reducer sets loading"] --> N2["Loading block replaces results"] --> N3["Page arrives"] --> N4["Merge records"] --> N5["Render new results block"]
```

## How the wallet implements it

[history.reducer.ts · L49–60](../../../frontend/src/app/features/history/data-access/history.reducer.ts#L49-L60)

```typescript
on(HistoryActions.nextPageRequested, (state) =>
  state.nextCursor ? { ...state, loading: true, error: null } : state,
),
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

The reducer sets loading when a cursor exists. It keeps the existing entities during the request, then merges the next page by ID. The collection can therefore contain the first page while the screen shows only placeholders.

[history.component.ts · L200–215](../../../frontend/src/app/features/history/history.component.ts#L200-L215)

```typescript
<!-- Results -->
<section class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden">
  @if (loading()) {
    <div class="p-6 space-y-3">
      <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
      <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
      <div class="h-12 bg-slate-100 rounded-xl animate-pulse"></div>
    </div>
  } @else if (items().length === 0) {
    <div
      class="p-10 text-center text-sm text-slate-500"
      i18n="@@history.no-transactions-match-your-filters"
    >
      No transactions match your filters.
    </div>
  } @else {
```

The template checks loading before the collection length. When Angular enters that branch it destroys the previous results view. Tracking by ID can reuse elements inside an active loop, but it cannot restore the old DOM nodes after the loop itself has been removed.

## What to check

With a delayed second page, inspect the first row before, during and after the request. In a browser check using a simulated feed, the original node disconnected at both tested widths. After the response, both records appeared in newly rendered rows.

---

Previous · [Responsive tables and transaction cards](responsive-history.md) · Next · [Accessible autocomplete and keyboard input](combobox.md)
