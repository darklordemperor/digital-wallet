# RxJS Observables and recipient search

**English** · [ภาษาไทย](../../th/concepts/rxjs.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · RxJS and reactive state

## How can the app search without sending a request for every letter?

Recipient search combines two changing inputs, the text and the selected bank. RxJS models each as a stream of values over time. Operators transform these streams into a sequence of screen states as the user types.

```mermaid
flowchart TD
    N0["Typed text"] --> N1["Trim"] --> N2["Wait for pause"] --> N3["Drop adjacent repeats"] --> N4["Combine latest"]
    N5["Bank selection"] --> N4 --> N6["Switch to latest search"] --> N7["Render state"]
```

## How the wallet implements it

[recipient-search.ts · L43–53](../../../frontend/src/app/shared/recipient/recipient-search.ts#L43-L53)

```typescript
const query = query$.pipe(
  map((value) => value.trim()),
  debounceTime(SEARCH_DEBOUNCE_MS, scheduler),
  distinctUntilChanged(),
);
const bank = bankCode$.pipe(distinctUntilChanged());
return combineLatest([query, bank]).pipe(
  switchMap(([text, bankCode]) => {
    if (!text) {
      return of<RecipientSearchState>({ status: 'idle' });
    }
```

The query waits for a [300 ms pause](../../../frontend/src/app/shared/recipient/recipient-search.ts#L24) and suppresses consecutive equal values after trimming. The bank stream also suppresses repeats. Once both have emitted, a change to either can start a search. An empty query returns idle.

[recipient-search.ts · L54–64](../../../frontend/src/app/shared/recipient/recipient-search.ts#L54-L64)

```typescript
    return search(text, bankCode).pipe(
      map((items): RecipientSearchState =>
        items.length ? { status: 'results', items } : { status: 'empty' },
      ),
      startWith<RecipientSearchState>({ status: 'loading' }),
      catchError(() => of<RecipientSearchState>({ status: 'error' })),
    );
  }),
  startWith<RecipientSearchState>({ status: 'idle' }),
  shareReplay({ bufferSize: 1, refCount: true }),
);
```

Each request starts in loading and ends with results, empty or error. Catching an error inside switchMap keeps the outer stream available for the next search. A new combined value replaces the previous subscription. The replay buffer shares the latest state while subscribed.

## What to check

Try entering two letters quickly, then adding a trailing space. The trimmed value is unchanged. Now change only the bank. [The timing tests](../../../frontend/src/app/shared/recipient/recipient-search.spec.ts#L24-L75) cover both interactions.

---

Previous · [Lazy chunk failures and global errors](chunk-recovery.md) · Next · [Converting Observables to Signals](rxjs-interop.md)
