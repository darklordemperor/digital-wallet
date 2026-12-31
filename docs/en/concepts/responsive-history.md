# Responsive tables and transaction cards

**English** · [ภาษาไทย](../../th/concepts/responsive-history.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Responsive design and accessibility

## How does one transaction feed fit both a laptop and a phone?

History uses a table for wide screens and a vertical list for compact ones. Both templates consume the same selected records. A layout change should not alter the active filter, trigger a second API request or change how money is calculated.

```mermaid
flowchart TD
    N0["History store"] --> N1["Selected transactions"]
    N1 --> N2["Desktop table"]
    N1 --> N3["Compact list"]
    N4["CSS breakpoint"] --> N5["Visible layout"]
```

## How the wallet implements it

[transaction-table.component.ts · L26–32](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L26-L32)

```typescript
<!-- Desktop Table -->
<div class="hidden md:block overflow-x-auto">
  <table class="w-full text-left border-collapse">
    <thead>
      <tr class="border-b border-slate-200 bg-slate-50 text-xs uppercase text-slate-500">
        <th class="px-6 py-3 font-semibold" i18n="@@history.date">Date</th>
        <th class="px-6 py-3 font-semibold" i18n="@@history.type">Type</th>
```

The table wrapper is hidden below the medium breakpoint. On larger screens its overflow setting lets a wide table scroll within its own region. The date and type headers use translation markers.

[transaction-table.component.ts · L95–105](../../../frontend/src/app/features/history/ui/transaction-table.component.ts#L95-L105)

```typescript
<ul class="md:hidden divide-y divide-slate-100">
  @for (tx of items(); track tx.id) {
    <li class="p-4 space-y-2">
      <div class="flex items-center justify-between gap-2">
        <span
          [class]="
            tx.direction === 'CREDIT'
              ? 'bg-emerald-50 text-emerald-700'
              : 'bg-red-50 text-red-700'
          "
          class="inline-flex items-center px-2.5 py-0.5 rounded-full text-xs font-semibold"
```

The compact list hides at the medium breakpoint. It tracks the same IDs as the table and chooses badge styling from the entry direction. Both loops can exist in the document even though CSS hides one. Hidden elements still contribute to DOM size.

## What to check

Compare the number of visible rows with the number of matching nodes in Elements. At 375 and 1280 pixels, check the same transactions and measure horizontal overflow. Track visible rows separately from [view replacement while loading](template-control-flow.md).

---

Previous · [Responsive navigation with Tailwind](responsive-layout.md) · Next · [Template control flow and loading states](template-control-flow.md)
