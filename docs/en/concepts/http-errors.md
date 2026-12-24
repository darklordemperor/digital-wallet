# HTTP error reporting and connectivity

**English** · [ภาษาไทย](../../th/concepts/http-errors.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · HTTP and error handling

## How does the app distinguish a disconnected browser from a server error?

An error response can prove the server is reachable. A timeout is less conclusive. The wallet tracks connection state separately from the question of whether a toast, a cooldown or an inline form message should appear.

```mermaid
flowchart TD
    N0["HTTP result"] --> N1["Connection evidence"]
    N1 --> N2["HTTP reply"] --> N3["Mark online"]
    N1 --> N4["Network failure"] --> N5["Mark offline"]
    N1 --> N6["Timeout"] --> N7["Leave state unchanged"]
    N0 --> N8["Choose feedback"]
```

## How the wallet implements it

[error.interceptor.ts · L22–42](../../../frontend/src/app/core/errors/error.interceptor.ts#L22-L42)

```typescript
return next(req).pipe(
  tap((event) => {
    if (event instanceof HttpResponse) {
      connectivity.markOnline();
    }
  }),
  catchError((error: unknown) => {
    if (error instanceof HttpErrorResponse) {
      if (error.status === 0 && !isTimeout(error)) {
        connectivity.markOffline();
      } else if (error.status !== 0) {
        // Any HTTP answer proves the server is reachable; a timeout proves nothing either way.
        connectivity.markOnline();
      }
      if (!silent) {
        report(error, toasts);
      }
    }
    return throwError(() => error);
  }),
);
```

A successful response marks the app online. A non-timeout status zero marks it offline. A nonzero HTTP error still indicates reachability. The silent flag can suppress global reporting while the error continues to the caller.

[error.interceptor.ts · L46–57](../../../frontend/src/app/core/errors/error.interceptor.ts#L46-L57)

```typescript
const info = describeHttpError(error, 'Something went wrong. Please try again.');
if (isTimeout(error)) {
  toasts.show('error', 'The server is taking too long to respond. Please try again.');
} else if (error.status === 0) {
  toasts.show('error', info.message);
} else if (error.status === 429) {
  toasts.rateLimited(info.retryAfterSeconds ?? 30);
} else if (error.status >= 500) {
  toasts.error(info);
} else if (error.status === 403 && info.code === 'FORBIDDEN') {
  toasts.error(info);
}
```

The reporting function distinguishes timeouts, network errors, rate limits, server failures and a specific forbidden response. A rate limit starts a cooldown using a server hint when present. Many business errors remain for the feature to explain.

## What to check

Read [the interceptor tests](../../../frontend/src/app/core/errors/error.interceptor.spec.ts#L36-L104). Check that a 429 starts the cooldown and that the same failure does not produce two messages when a feature also handles it.

---

Previous · [HttpClient interceptor order](http-interceptors.md) · Next · [Mapping HTTP failures with Either](either.md)
