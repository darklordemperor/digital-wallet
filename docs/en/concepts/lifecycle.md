# Component lifecycle and cleanup

**English** · [ภาษาไทย](../../th/concepts/lifecycle.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular startup and routing

## When should an open notification connection close?

The signed-in application shell survives many page changes. It is a natural owner for a connection that should remain active across those pages. When the shell leaves the screen, the service must stop current work and future reconnect attempts.

```mermaid
flowchart TD
    N0["Shell created"] --> N1["Customer session"] --> N2["Open stream"] --> N3["Navigate between children"] --> N4["Keep stream"]
    N5["Shell destroyed"] --> N6["Cancel timer"] --> N7["Abort stream"]
```

## How the wallet implements it

[app-shell.component.ts · L441–449](../../../frontend/src/app/layout/app-shell.component.ts#L441-L449)

```typescript
ngOnInit(): void {
  if (!this.auth.isAdmin()) {
    this.notifications.connect();
  }
}

ngOnDestroy(): void {
  this.notifications.disconnect();
}
```

Angular calls ngOnInit when the shell is initialized. The shell connects for customer sessions and skips the connection for admins. Its ngOnDestroy hook disconnects the service when Angular removes the shell.

[notification-stream.service.ts · L17–33](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L17-L33)

```typescript
connect(): void {
  if (this.active || typeof fetch === 'undefined') {
    return;
  }
  this.active = true;
  void this.openStream();
}

disconnect(): void {
  this.active = false;
  if (this.reconnectTimer) {
    clearTimeout(this.reconnectTimer);
    this.reconnectTimer = null;
  }
  this.abortController?.abort();
  this.abortController = null;
}
```

The service guards against duplicate connections. Disconnect marks the service inactive, clears a scheduled reconnect and aborts the current request. Closing only the request could leave a timer ready to open another connection.

## What to check

Compare the shell lifetime with [the live stream client](angular-stream-client.md). Test leaving the authenticated area while a reconnect is pending as well as while the stream is active.

---

Previous · [Route-scoped dependency injection](route-providers.md) · Next · [Reactive Forms and typed controls](reactive-forms.md)
