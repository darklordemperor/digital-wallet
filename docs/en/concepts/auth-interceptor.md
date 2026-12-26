# Angular authentication interceptor

**English** · [ภาษาไทย](../../th/concepts/auth-interceptor.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Browser sessions

## Why can a page reload show a user before an API request succeeds?

The browser keeps display information across reloads while the access token lives in memory. Restoring the known session lets Angular choose a page. The first protected request may still need a fresh credential.

```mermaid
flowchart TD
    N0["Reload"] --> N1["Session metadata available"] --> N2["Access token absent"] --> N3["Renew"] --> N4["Send bearer request"]
    N5["Existing token"] --> N4 --> N6["HTTP 401"] --> N7["Check for newer token"]
```

## How the wallet implements it

[auth.service.ts · L42–54](../../../frontend/src/app/core/auth/auth.service.ts#L42-L54)

```typescript
private readonly sessionSignal = signal<StoredSession | null>(this.loadSession());
private readonly accessTokenSignal = signal<string | null>(null);
private accessTokenAt = 0;
private refreshInFlight: Observable<RefreshResponse> | null = null;

private readonly signOutNoticeSignal = signal<SignOutNotice | null>(null);

readonly signOutNotice = this.signOutNoticeSignal.asReadonly();
readonly session = this.sessionSignal.asReadonly();
readonly user = computed(() => this.sessionSignal()?.user ?? null);
/** Null when signed out, and after a reload until the first refresh. */
readonly accessToken = this.accessTokenSignal.asReadonly();
readonly isAuthenticated = computed(() => this.sessionSignal() !== null);
```

The session signal and access token signal are separate. The stored session can exist while the access token is null. This explains why a route guard can allow navigation before the backend has accepted the new request.

[auth.interceptor.ts · L18–30](../../../frontend/src/app/core/interceptors/auth.interceptor.ts#L18-L30)

```typescript
const token = auth.accessToken();
if (!token) {
  // After a reload the session is known but the token is gone.
  return auth.isAuthenticated() ? renewAndSend() : next(req);
}
return send(token).pipe(
  catchError((error: unknown) => {
    if (!(error instanceof HttpErrorResponse && error.status === 401 && auth.isAuthenticated())) {
      return throwError(() => error);
    }
    // Another call may have renewed the token while this one was running.
    const current = auth.accessToken();
    return current && current !== token ? send(current) : renewAndSend();
```

The interceptor renews when session metadata exists but the token is missing. On a 401 it checks whether another call has already refreshed. If it finds a newer token, it uses that value. Other errors propagate to the caller.

## What to check

Read [the auth path exclusion](../../../frontend/src/app/core/interceptors/auth.interceptor.ts#L6-L16). It prevents the renewal request itself from recursively triggering renewal. Compare this with [transient HTTP retries](http-retries.md), which handle different failures.

---

Previous · [HttpOnly cookies and CSRF](csrf.md) · Next · [Sharing refresh requests across tabs](refresh-coordination.md)
