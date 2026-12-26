# Proxying Server-Sent Events

**English** · [ภาษาไทย](../../th/concepts/nginx-streaming.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · nginx and browser delivery

## Why could a notification be saved but appear late in an open tab?

An inbox request returns a complete document. A live event stream stays open and delivers small pieces over time. A proxy that collects output before forwarding it can delay those pieces even while the service is sending them.

```mermaid
flowchart TD
    N0["Inbox committed"] --> N1["Live update"] --> N2["Spring SSE emitter"] --> N3["nginx stream location"] --> N4["Open browser tab"]
```

## How the wallet implements it

[nginx.conf · L51–62](../../../frontend/nginx.conf#L51-L62)

```nginx
location = /api/v1/notifications/stream {
    proxy_pass http://notification;
    # An instance that died is noticed quickly, and the request goes to another one.
    proxy_connect_timeout 1s;
    proxy_http_version 1.1;
    proxy_set_header Connection "";
    proxy_set_header Host $host;
    proxy_set_header X-Request-Id $request_id;
    proxy_buffering off;
    proxy_cache off;
    proxy_read_timeout 1h;
}
```

The exact stream location selects the notification service, disables buffering and proxy caching and clears the connection header for HTTP/1.1. The one-hour read timeout concerns inactivity between reads. It does not promise a one-hour connection lifetime.

[SseNotificationHub.java · L37–50](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/SseNotificationHub.java#L37-L50)

```java
public void sendToUser(UUID userId, String eventName, String json) {
    CopyOnWriteArrayList<SseEmitter> emitters = emittersByUser.get(userId);
    if (emitters == null || emitters.isEmpty()) {
        return;
    }
    for (SseEmitter emitter : emitters) {
        try {
            emitter.send(SseEmitter.event().name(eventName).data(json));
        } catch (IOException | IllegalStateException ex) {
            // The page was closed, maybe at this very moment.
            removeEmitter(userId, emitter);
        }
    }
}
```

The service sends named events to local emitters belonging to the target user. It removes connections that fail during a send. An offline user can still read the durable inbox when the page opens again.

## What to check

If the item is visible after refreshing, compare the browser’s open stream with the stored inbox. Check [cross-instance delivery](redis.md) if a second notification instance is involved.

---

Previous · [Service discovery and load balancing](nginx-balancing.md) · Next · [SPA fallback and browser caching](spa-routing.md)
