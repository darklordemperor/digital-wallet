# Lazy chunk failures and global errors

**English** · [ภาษาไทย](../../th/concepts/chunk-recovery.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · HTTP and error handling

## What if an old browser tab requests a file from a previous release?

A tab can keep running an earlier build while a newer one is deployed. Opening a lazy page may then request a file that no longer exists. The application has a global error handler for recognized chunk-load failures and other unexpected errors.

```mermaid
flowchart TD
    N0["Unhandled error"] --> N1["Unwrap cause"]
    N1 --> N2["Chunk failure"] --> N3["Check reload cooldown"]
    N3 --> N4["Allowed"] --> N5["Reload document"]
    N3 --> N6["Recent reload"] --> N7["Show message"]
    N1 --> N8["Handled HTTP failure"] --> N9["Avoid duplicate toast"]
```

## How the wallet implements it

[global-error-handler.ts · L29–46](../../../frontend/src/app/core/errors/global-error-handler.ts#L29-L46)

```typescript
handleError(error: unknown): void {
  const unwrapped = unwrap(error);
  if (isChunkLoadError(unwrapped) && this.reloadOnce()) {
    return;
  }
  console.error(unwrapped);
  // HTTP failures (raw, or as a domain FailureEntity) are reported by errorInterceptor or by the caller.
  if (unwrapped instanceof HttpErrorResponse || unwrapped instanceof FailureEntity) {
    return;
  }
  this.telemetry.recordError(unwrapped, 'GlobalErrorHandler');
  this.toasts.show(
    'error',
    isChunkLoadError(unwrapped)
      ? 'A new version is available. Please reload the page.'
      : 'Something went wrong. Please reload the page if the problem continues.',
  );
}
```

The handler first tries to recover from a recognized chunk error. If it cannot, the customer sees a reload message. Known HTTP and domain failures are left to their existing handlers. Other unexpected errors get a general message.

[global-error-handler.ts · L48–60](../../../frontend/src/app/core/errors/global-error-handler.ts#L48-L60)

```typescript
private reloadOnce(): boolean {
  const win = this.document.defaultView;
  if (!win) {
    return false;
  }
  const last = Number(win.sessionStorage.getItem(CHUNK_RELOAD_KEY) ?? 0);
  if (Date.now() - last < CHUNK_RELOAD_COOLDOWN_MS) {
    return false; // already reloaded recently: do not loop
  }
  win.sessionStorage.setItem(CHUNK_RELOAD_KEY, String(Date.now()));
  win.location.reload();
  return true;
}
```

The handler records a timestamp in session storage before calling reload. A second failure during the cooldown cannot immediately reload again. A full reload also resets transient component state.

## What to check

Compare [lazy loading](lazy-loading.md) with [the nginx fallback](spa-routing.md). Missing script files should produce a real 404. This recovery path depends on the error reaching the registered handler and matching its chunk-error check.

---

Previous · [Authenticated SSE in the browser](angular-stream-client.md) · Next · [RxJS Observables and recipient search](rxjs.md)
