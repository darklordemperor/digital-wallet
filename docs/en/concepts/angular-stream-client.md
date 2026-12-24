# Authenticated SSE in the browser

**English** · [ภาษาไทย](../../th/concepts/angular-stream-client.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · HTTP and error handling

## Why does the live inbox have its own token handling?

The notification client reads a long-running event stream through the browser fetch API. Angular’s HttpClient interceptors do not wrap this request. The service supplies its own bearer header, handles renewal and decodes the incoming bytes.

```mermaid
flowchart TD
    N0["Open stream"] --> N1["Obtain token"] --> N2["Fetch event stream"]
    N2 --> N3["401"] --> N4["Refresh and reconnect"]
    N2 --> N5["Read bytes"] --> N6["Buffer incomplete event"] --> N7["Handle complete block"]
```

## How the wallet implements it

[notification-stream.service.ts · L46–67](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L46-L67)

```typescript
this.abortController = new AbortController();
try {
  const token =
    this.auth.accessToken() ?? (await firstValueFrom(this.auth.refresh())).accessToken;
  if (!this.active) {
    return;
  }
  const response = await fetch('/api/v1/notifications/stream', {
    headers: {
      Authorization: `Bearer ${token}`,
      Accept: 'text/event-stream',
    },
    signal: this.abortController.signal,
  });

  if (response.status === 401) {
    // This is not an HttpClient call, so nothing else renews an expired token.
    await firstValueFrom(this.auth.refresh());
  }
  if (!response.ok || !response.body) {
    this.scheduleReconnect();
    return;
```

The service obtains a token from memory or waits for refresh. It checks that the stream is still wanted before opening the request. A 401 triggers renewal and an unsuccessful response schedules another connection attempt.

[notification-stream.service.ts · L70–84](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L70-L84)

```typescript
const reader = response.body.getReader();
const decoder = new TextDecoder();
let buffer = '';

while (this.active) {
  const { done, value } = await reader.read();
  if (done) {
    break;
  }
  buffer += decoder.decode(value, { stream: true });
  const blocks = buffer.split('\n\n');
  buffer = blocks.pop() ?? '';
  for (const block of blocks) {
    this.handleSseBlock(block);
  }
```

A network read may contain half an event or several complete ones. The decoder appends text to a buffer, splits complete blocks on blank lines and keeps the final unfinished part for the next read.

## What to check

Inspect [the reconnect timer](../../../frontend/src/app/core/notifications/notification-stream.service.ts#L118-L125) and [shell cleanup](lifecycle.md). If the stored inbox is correct but live messages are delayed, also check [nginx buffering](nginx-streaming.md).

---

Previous · [Mapping HTTP failures with Either](either.md) · Next · [Lazy chunk failures and global errors](chunk-recovery.md)
