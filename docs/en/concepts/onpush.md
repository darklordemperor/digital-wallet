# OnPush rendering

**English** · [ภาษาไทย](../../th/concepts/onpush.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Angular

## Does every screen need checking after every interaction?

Angular evaluates template bindings to decide what to update. OnPush lets Angular skip eligible clean component subtrees. The history screen still needs to respond when its own data changes.

```mermaid
flowchart TD
    N0["History state changes"] --> N1["Selector signal changes"] --> N2["History marked for checking"] --> N3["Bindings evaluated"]
    N4["Click inside History"] --> N2
```

## How the wallet implements it

[history.component.ts · L27–29](../../../frontend/src/app/features/history/history.component.ts#L27-L29)

```typescript
selector: 'app-history',
imports: [ThbCurrencyPipe, DatePipe, RouterLink, SkeletonComponent],
changeDetection: ChangeDetectionStrategy.OnPush,
```

The component opts into this checking strategy. Input changes, events in the subtree and changes to signals read by the template can cause checks. OnPush does not freeze the view.

[history.facade.ts · L10–14](../../../frontend/src/app/features/history/data-access/history.facade.ts#L10-L14)

```typescript
readonly items = this.store.selectSignal(historyFeature.selectAll);
readonly loading = this.store.selectSignal(historyFeature.selectLoading);
readonly error = this.store.selectSignal(historyFeature.selectError);
readonly errorReported = this.store.selectSignal(historyFeature.selectErrorReported);
readonly hasMore = this.store.selectSignal(historyFeature.selectHasMore);
```

The facade exposes store selections as signals. When the template reads one, Angular can track that dependency. A change to the selected loading flag can update the display without manual subscription bookkeeping.

## What to check

Record a filter change in Angular DevTools. Compare the History check with an unrelated clean subtree. A component check and a browser DOM mutation are different measurements.

---

Previous · [NgRx Entity](ngrx-entity.md) · Next · [List rendering and stable IDs](list-tracking.md)
