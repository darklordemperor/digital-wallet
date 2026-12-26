# Sharing refresh requests across tabs

**English** · [ภาษาไทย](../../th/concepts/refresh-coordination.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Browser sessions

## Do five simultaneous API calls need five token renewals?

A dashboard can request several resources at once. All calls in one tab share the same access token. Separate tabs have separate JavaScript memory but share the refresh cookie, so the wallet coordinates at two levels.

```mermaid
flowchart TD
    N0["Call A"] --> N1["Shared observable"]
    N2["Call B"] --> N1
    N1 --> N3["Browser lock"] --> N4["Refresh endpoint"]
    N5["Another tab"] --> N3
    N4 --> N6["Result for subscribers"]
```

## How the wallet implements it

[auth.service.ts · L124–132](../../../frontend/src/app/core/auth/auth.service.ts#L124-L132)

```typescript
refresh(): Observable<RefreshResponse> {
  this.refreshInFlight ??= from(this.withRefreshLock(() => this.requestRefresh())).pipe(
    finalize(() => {
      this.refreshInFlight = null;
    }),
    shareReplay({ bufferSize: 1, refCount: false }),
  );
  return this.refreshInFlight;
}
```

The first caller creates the in-flight observable. Later callers in the same tab subscribe to it. The replay buffer shares the response, and finalize clears the reference so a future renewal can start.

[auth.service.ts · L169–173](../../../frontend/src/app/core/auth/auth.service.ts#L169-L173)

```typescript
/** Browsers offer locks on HTTPS and localhost only, the same places where the session cookies work. */
private withRefreshLock<T>(work: () => Promise<T>): Promise<T> {
  const locks = typeof navigator === 'undefined' ? undefined : navigator.locks;
  return locks ? (locks.request(REFRESH_LOCK, work) as Promise<T>) : work();
}
```

Where Web Locks is available, tabs take turns performing work under one lock name. Tabs serialize their calls and keep their access tokens in separate memory. If locks are unavailable, the work runs directly.

## What to check

Inspect [the response handler](../../../frontend/src/app/core/auth/auth.service.ts#L148-L167). A late response updates the access token signal only if the current session still belongs to the initiating user. A network error and a rejected refresh also have different effects.

---

Previous · [Angular authentication interceptor](auth-interceptor.md) · Next · [Rate limiting and HTTP 429](rate-limiting.md)
