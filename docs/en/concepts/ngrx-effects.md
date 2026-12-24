# NgRx Effects and RxJS

**English** · [ภาษาไทย](../../th/concepts/ngrx-effects.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Angular

## What if a slow search finishes last?

Mali selects incoming payments and quickly switches to outgoing payments. The first result is obsolete. Two quick presses of Load more have different meaning because both ask for the same page.

```mermaid
flowchart TD
    N0["Filter A"] --> N1["Search A"]
    N2["Filter B"] --> N3["Cancel subscription A"] --> N4["Search B"] --> N5["Display B"]
    N6["Load more"] --> N7["Request next page"] --> N8["Merge once"]
    N9["Second click while busy"] --> N10["Ignore extra click"]
```

## How the wallet implements it

[history.effects.ts · L74–78](../../../frontend/src/app/features/history/data-access/history.effects.ts#L74-L78)

```typescript
switchMap(({ filters, userId }) =>
  fetchPage(viewFeed, filters, null, userId).pipe(
    takeUntil(actions$.pipe(ofType(SessionActions.userChanged))),
  ),
),
```

The first-page effect uses `switchMap`. Starting a new search unsubscribes from the previous observable. The server may still finish work already started. A session change also ends the subscription.

[history.effects.ts · L105–111](../../../frontend/src/app/features/history/data-access/history.effects.ts#L105-L111)

```typescript
exhaustMap(({ filters, cursor, userId }) =>
  fetchPage(viewFeed, filters, cursor, userId).pipe(
    takeUntil(
      actions$.pipe(ofType(HistoryActions.filtersChanged, SessionActions.userChanged)),
    ),
  ),
),
```

For pagination, `exhaustMap` accepts the first request and ignores extra clicks while it runs. A filter or user change ends that request. Replacing this operator with a queue could request the same cursor repeatedly.

## What to check

Read the rapid-click and mid-request cases in [history.store.spec.ts](../../../frontend/src/app/features/history/data-access/history.store.spec.ts). Check how many requests are created and which rows survive.

---

Previous · [NgRx Store and reducers](ngrx-store.md) · Next · [NgRx Entity](ngrx-entity.md)
