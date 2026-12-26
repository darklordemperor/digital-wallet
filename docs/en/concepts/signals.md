# Angular Signals

**English** · [ภาษาไทย](../../th/concepts/signals.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Angular

## Which values belong to one screen?

When Mali starts an export, only the history screen needs to show the progress indicator. A writable signal records a value that the template can read and react to. A computed signal derives a value from other signals.

```mermaid
flowchart TD
    N0["Export starts"] --> N1["exporting becomes true"] --> N2["Button disabled"]
    N3["Export completes"] --> N4["exporting becomes false"] --> N5["Button enabled"]
```

## How the wallet implements it

[history.component.ts · L409–411](../../../frontend/src/app/features/history/history.component.ts#L409-L411)

```typescript
protected readonly exporting = signal(false);
protected readonly downloadingPdf = signal(false);
protected readonly statementMonth = signal(new Date().toISOString().slice(0, 7));
```

These values have the lifetime of the screen instance. Calling `exporting()` reads the current value. The export handler calls `exporting.set(true)` before starting and clears it on success or failure.

[history.component.ts · L147–154](../../../frontend/src/app/features/history/history.component.ts#L147-L154)

```typescript
  [disabled]="exporting()"
  aria-label="Export CSV of the filtered transactions"
  i18n-aria-label="@@history.export-csv-of-the-filtered-transactions"
  class="h-10 rounded-xl border border-slate-300 bg-white px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 whitespace-nowrap cursor-pointer disabled:opacity-40"
>
  @if (exporting()) {
    <ng-container i18n="@@history.exporting">Exporting…</ng-container>
  } @else {
```

The template uses one signal for two jobs. It prevents repeated clicks and changes the caption. Keeping two flags for these jobs could leave the caption and button in disagreement.

## What to check

Follow `exporting.set` through the component. Check the failure path as well as success. A failed export should allow another attempt.

---

Previous · [Modular monolith](modular-monolith.md) · Next · [Computed Signals](computed.md)
