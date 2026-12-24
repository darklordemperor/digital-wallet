# Server-Sent Events

**English** · [ภาษาไทย](../../th/concepts/sse.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Infrastructure and delivery

## How does a notification appear without refreshing the page?

A browser opens a long-lived HTTP connection. The notification service can send named events over that connection as new inbox items appear. Each open tab can have a separate connection for the same user.

```mermaid
flowchart TD
    N0["Browser connects"] --> N1["Register emitter"] --> N2["Connected event"]
    N3["Inbox update"] --> N4["Find emitters for user"] --> N5["Send to open tabs"]
    N6["Tab closes"] --> N7["Remove emitter"]
```

## How the wallet implements it

[SseNotificationHub.java · L24–34](../../../notification-service/src/main/java/com/example/notification/adapter/in/web/SseNotificationHub.java#L24-L34)

```java
Runnable cleanup = () -> removeEmitter(userId, emitter);
emitter.onCompletion(cleanup);
emitter.onTimeout(cleanup);
emitter.onError(ex -> cleanup.run());

try {
    emitter.send(SseEmitter.event().name("connected").data("{\"status\":\"connected\"}"));
} catch (IOException ex) {
    cleanup.run();
}
return emitter;
```

The service registers cleanup callbacks for completion, timeout and error. It also sends a connected event. This acknowledges the stream, not any individual payment.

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

Delivery looks up the target user’s connections and sends a named event to each. No active page means there is no live work to do. If a tab closes during a send, its emitter is removed.

## What to check

Inspect the browser Network panel while the inbox is open. Look for an open event stream and a transfer-received event after a simulated transfer. When offline, use the stored inbox as the source of truth.

---

Previous · [Redis Pub/Sub](redis.md) · Next · [Prometheus metrics](prometheus.md)
