# RxJS marble tests and virtual time

**English** · [ภาษาไทย](../../th/concepts/marble-tests.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · RxJS and reactive state

## How can we test a 300 ms pause without waiting for a real timer?

The recipient search accepts a scheduler. Its tests can move a virtual clock through several keystrokes and delayed responses. Letters stand for values on the timeline. This makes the sequence of UI states part of the assertion.

```mermaid
flowchart TD
    N0["Virtual keystrokes"] --> N1["Advance simulated clock"] --> N2["Debounce expires"] --> N3["Fake response"] --> N4["Compare expected state timeline"]
```

## How the wallet implements it

[recipient-search.spec.ts · L9–22](../../../frontend/src/app/shared/recipient/recipient-search.spec.ts#L9-L22)

```typescript
describe('createRecipientSearch (marbles)', () => {
  let scheduler: TestScheduler;
  beforeEach(() => {
    scheduler = new TestScheduler((actual, expected) => expect(actual).toEqual(expected));
  });

  const states = {
    i: { status: 'idle' } as RecipientSearchState,
    l: { status: 'loading' } as RecipientSearchState,
    m: { status: 'results', items: [mom] } as RecipientSearchState,
    x: { status: 'results', items: [max] } as RecipientSearchState,
    e: { status: 'error' } as RecipientSearchState,
    n: { status: 'empty' } as RecipientSearchState,
  };
```

The TestScheduler compares emitted notifications against expected notifications. Short labels represent idle, loading, results, error and empty states. Reading this dictionary first makes the timing expression easier to follow.

[recipient-search.spec.ts · L24–39](../../../frontend/src/app/shared/recipient/recipient-search.spec.ts#L24-L39)

```typescript
it('searches once after typing pauses and ignores the same text again', () => {
  scheduler.run(({ cold, hot, expectObservable }) => {
    // "m", "mo" quickly, pause; then "mo " (same after trim)
    const query = hot('a 50ms b 400ms c', { a: 'm', b: 'mo', c: 'mo ' });
    const bank = cold('z', { z: '' });
    const calls: string[] = [];
    const search = (q: string): Observable<SavedRecipient[]> => {
      calls.push(q);
      return cold('10ms r|', { r: [mom] });
    };
    const result = createRecipientSearch(query, bank, search, scheduler);
    expectObservable(result, '^ 900ms !').toBe('i 350ms l 9ms m', states);
    scheduler.flush();
    expect(calls).toEqual(['mo']);
  });
});
```

The hot input supplies m, mo and a later mo with a trailing space. A cold response begins when the search subscribes. The expected sequence checks when loading and results occur. The final assertion checks that the search was called only once.

## What to check

Compare [the search function](../../../frontend/src/app/shared/recipient/recipient-search.ts#L39-L46) with the test. Injecting the scheduler lets production use normal timers and the test control time. A changed debounce interval should prompt a review of both the timing and the request count.

---

Previous · [Bounded polling with RxJS](rxjs-polling.md) · Next · [NgRx DevTools and state masking](ngrx-devtools.md)
