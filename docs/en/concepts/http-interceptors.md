# HttpClient interceptor order

**English** · [ภาษาไทย](../../th/concepts/http-interceptors.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · HTTP and error handling

## Why does the customer see one error after several attempts?

The wallet installs three functions around Angular HTTP calls. Requests enter in the registered order. Responses and errors travel back through the nested handlers. Their order determines which layer can recover before a message reaches the screen.

```mermaid
flowchart TD
    N0["Request"] --> N1["Error handler"] --> N2["Authentication"] --> N3["Resilience"] --> N4["HTTP transport"]
    N5["Transport failure"] --> N6["Retry decision"] --> N7["Renewal decision"] --> N8["Final error reporting"]
```

## How the wallet implements it

[app.config.ts · L36–39](../../../frontend/src/app/app.config.ts#L36-L39)

```typescript
// Order matters (outermost first): resilienceInterceptor retries each attempt with the current token,
// authInterceptor refreshes a 401, and errorInterceptor only reports what is left.
provideHttpClient(withInterceptors([errorInterceptor, authInterceptor, resilienceInterceptor])),
{ provide: ErrorHandler, useClass: GlobalErrorHandler },
```

The error interceptor is outermost. The authentication interceptor adds a token or renews it. The resilience interceptor is closest to the transport, so it can retry eligible transient failures before the outer layers see them. A 401 and a 503 follow different paths.

[auth.interceptor.ts · L23–32](../../../frontend/src/app/core/interceptors/auth.interceptor.ts#L23-L32)

```typescript
return send(token).pipe(
  catchError((error: unknown) => {
    if (!(error instanceof HttpErrorResponse && error.status === 401 && auth.isAuthenticated())) {
      return throwError(() => error);
    }
    // Another call may have renewed the token while this one was running.
    const current = auth.accessToken();
    return current && current !== token ? send(current) : renewAndSend();
  }),
);
```

A 401 reaching the authentication layer can trigger another send using a newer token or a refresh. Other failures propagate. The outer error interceptor can report a final failure after the inner handlers have finished.

## What to check

Trace a 503 with a short Retry-After through [retry rules](http-retries.md), then compare it with [token renewal](auth-interceptor.md). The [SSE client](angular-stream-client.md) uses fetch and implements its own handling.

---

Previous · [Sharing HTTP results with shareReplay](observable-sharing.md) · Next · [HTTP error reporting and connectivity](http-errors.md)
