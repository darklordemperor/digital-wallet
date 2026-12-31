# Angular TestBed and Vitest

**English** · [ภาษาไทย](../../th/concepts/vitest.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Browser and performance testing

## How can the History screen be tested without a running API?

Angular TestBed creates the component and its dependency graph. Vitest runs the spec and checks its expectations. This setup keeps the real history store and effects while supplying predictable API and authentication responses.

```mermaid
flowchart TD
    N0["Render History"] --> N1["Facade"] --> N2["NgRx store and effects"] --> N3["Test API"]
    N3 --> N4["Controlled response"] --> N5["Rendered rows"]
    N3 --> N6["Inspect arguments"]
```

## How the wallet implements it

[history.component.spec.ts · L44–57](../../../frontend/src/app/features/history/history.component.spec.ts#L44-L57)

```typescript
await TestBed.configureTestingModule({
  imports: [HistoryComponent],
  providers: [
    provideRouter([]),
    {
      provide: WalletApiService,
      useValue: { getTransactionFeed, exportTransactionsCsv, downloadStatementPdf },
    },
    { provide: AuthService, useValue: { user: signal({ id: 'u-1' }) } },
    provideStore(),
    provideState(historyFeature),
    provideEffects(historyEffects, { sessionChanged }),
  ],
}).compileComponents();
```

The test imports the standalone component and registers the feature state. It replaces WalletApiService and AuthService through providers. This lets the test observe what the screen asks for without starting Spring Boot.

[history.component.spec.ts · L91–101](../../../frontend/src/app/features/history/history.component.spec.ts#L91-L101)

```typescript
it('loads the first keyset page without filters', () => {
  render();

  expect(getTransactionFeed).toHaveBeenCalledWith({
    type: '',
    from: undefined,
    to: undefined,
    cursor: null,
    limit: 10,
  });
});
```

Rendering should request a first page of ten items with an empty type filter and a null cursor. This assertion catches a wrong default even if a test response happens to display plausible rows.

## What to check

From `frontend/`, run `npm test -- --watch=false --include="**/history.component.spec.ts"`. Compare [the store tests](../../../frontend/src/app/features/history/data-access/history.store.spec.ts) for cancellation and duplicate-page scenarios that can be exercised without rendering a screen.

---

Previous · [Kafka event contract tests](event-contracts.md) · Next · [Playwright browser tests](playwright.md)
