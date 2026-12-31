# List rendering and stable IDs

**English** · [ภาษาไทย](../../th/concepts/list-tracking.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Angular

## When does a transaction keep its row?

The browser has real row elements with focus and other local state. Angular needs a reliable way to match incoming data to those elements even when a response creates new objects.

```mermaid
flowchart TD
    N0["Row B in the active loop"] --> N1["Match ID B"] --> N2["Reuse row B"]
    N3["New object B"] --> N1
    N4["New object C"] --> N5["Create row C"]
```

## How the wallet implements it

[transaction-table.component.ts · L45–49](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L45-L49)

```typescript
@for (tx of items(); track tx.id) {
  <tr class="hover:bg-slate-50/70">
    <td class="px-6 py-4 text-slate-600 whitespace-nowrap">
      {{ tx.createdAt | date: 'medium' }}
    </td>
```

The desktop table tracks each transaction by its ID. If the order changes, Angular can move an existing element. Tracking by position would associate an element with whichever transaction moved into that position.

[transaction-table.component.ts · L96–98](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L96-L98)

```typescript
@for (tx of items(); track tx.id) {
  <li class="p-4 space-y-2">
    <div class="flex items-center justify-between gap-2">
```

The compact layout makes the same identity choice. Each loop manages its own elements. Tracking keeps identity within a loop and does not limit the length of the collection.

## What to check

Select the first transaction in browser Elements and save it with `const first = $0` in the console. Slow the next request and click **Load more**. When [loading placeholders](template-control-flow.md) replace the results, `first.isConnected` becomes `false`. After the response, find the same transaction again. Its ID survived in the store, but its original element belonged to a loop that Angular removed.

---

Previous · [OnPush rendering](onpush.md) · Next · [Decimal money and PostgreSQL constraints](money.md)
