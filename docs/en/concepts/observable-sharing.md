# Sharing HTTP results with shareReplay

**English** · [ภาษาไทย](../../th/concepts/observable-sharing.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular HTTP data access

## Do multiple screens need separate requests for the bank list?

Bank choices rarely change while the customer is using the app. The API service retains one observable so multiple callers can subscribe to the same result. This is an in-memory frontend optimization with a different lifetime from Redis.

```mermaid
flowchart TD
    N0["First caller"] --> N1["Create shared observable"] --> N2["HTTP bank list"] --> N3["Replay latest result"]
    N4["Later caller"] --> N5["Existing observable"] --> N3
    N3 --> N6["Transfer screen"]
    N3 --> N7["Receipt screen"]
```

## How the wallet implements it

[recipient-api.service.ts · L13–22](../../../frontend/src/app/core/api/recipient-api.service.ts#L13-L22)

```typescript
export class RecipientApiService {
  private readonly http = inject(HttpClient);

  /** The bank list rarely changes: fetched once per app session and shared. */
  private banks$: Observable<Bank[]> | null = null;

  banks(): Observable<Bank[]> {
    this.banks$ ??= this.http.get<Bank[]>('/api/v1/banks').pipe(shareReplay(1));
    return this.banks$;
  }
```

The first call creates the observable. A subscription starts the request. The stored observable and replay buffer let later subscribers receive a successful result without starting another request for the same list. A full document reload creates a new application instance.

[transfer.facade.ts · L48–50](../../../frontend/src/app/features/transfer/data-access/transfer.facade.ts#L48-L50)

```typescript
banks(): Observable<readonly BankEntity[]> {
  return this.listBanks.execute().pipe(foldOrThrow());
}
```

The transfer facade asks a use case for the list. It need not manage the shared response itself. The [receipt screen](../../../frontend/src/app/features/receipt/receipt.component.ts#L276-L285) also asks for banks to display a human-readable channel label.

## What to check

Inspect calls to /api/v1/banks during navigation within one app session. Compare this long-lived result with [refresh coordination](refresh-coordination.md), where the shared observable reference is deliberately cleared when renewal finishes.

---

Previous · [HttpClient query parameters](http-client.md) · Next · [HttpClient interceptor order](http-interceptors.md)
