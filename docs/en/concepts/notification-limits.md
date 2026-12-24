# Notification request limits

**English** · [ภาษาไทย](../../th/concepts/notification-limits.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Distributed rate limiting

## Can reconnecting the live stream consume the inbox reading budget?

The notification service has its own limiter. Opening an event stream and requesting ordinary API data select separate per-user keys. The service can therefore slow repeated reconnects without spending the customer’s ordinary request allowance.

```mermaid
flowchart TD
    N0["Authenticated request"] --> N1["Stream path"] --> N2["Stream bucket"]
    N0 --> N3["Other path"] --> N4["API bucket"]
    N2 --> N5["Check allowance"]
    N4 --> N5
    N5 --> N6["Positive wait"] --> N7["HTTP 429"]
```

## How the wallet implements it

[RateLimitFilter.java · L38–49](../../../notification-service/src/main/java/com/example/notification/config/RateLimitFilter.java#L38-L49)

```java
Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
if (limits.enabled()
        && authentication != null
        && authentication.getPrincipal() instanceof AuthenticatedUser user) {
    boolean stream = request.getRequestURI().endsWith("/notifications/stream");
    String rule = stream ? "notification-stream" : "notification";
    long wait = limiter.tryConsume(
            rule + ":user:" + user.userId(), stream ? limits.streamPerMinute() : limits.requestsPerMinute());
    if (wait > 0) {
        meterRegistry.counter("wallet.ratelimit.rejected", "rule", rule).increment();
        response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(wait));
        problemWriter.write(
```

The filter chooses the rule from the URI and appends the authenticated user ID. The [configured defaults](../../../notification-service/src/main/resources/application.yml#L107-L111) are 30 stream requests and 240 ordinary requests per minute. The filter counts the HTTP request that opens the stream. It does not consume a token for each message sent along it.

[RateLimiter.java · L74–92](../../../notification-service/src/main/java/com/example/notification/config/RateLimiter.java#L74-L92)

```java
/** Takes one token. Returns 0 when allowed, otherwise the seconds until the next token. */
public long tryConsume(String key, int perMinute) {
    Long failedAt = redisFailedAt;
    if (redisEnabled && (failedAt == null || nanoTime.getAsLong() - failedAt >= REDIS_PAUSE_NANOS)) {
        try {
            Long wait = redis.execute(TAKE, List.of(KEY_PREFIX + key), Integer.toString(perMinute));
            redisFailedAt = null;
            return wait == null ? 0 : wait;
        } catch (DataAccessException ex) {
            redisFailedAt = nanoTime.getAsLong();
            redisErrors.increment();
            log.warn(
                    "Redis failed ({}): this instance counts requests by itself for 30 s",
                    ex.getClass().getSimpleName());
        }
    }
    long now = nanoTime.getAsLong();
    return buckets.computeIfAbsent(key, k -> new Bucket(perMinute, now)).take(perMinute, now);
}
```

A failed Redis call starts a [30-second pause](../../../notification-service/src/main/java/com/example/notification/config/RateLimiter.java#L28-L31). This service counts locally during the pause. A later request can try Redis again. This differs from the wallet backend’s three-failure threshold and half-open probe.

## What to check

In [the outage test](../../../notification-service/src/test/java/com/example/notification/config/RateLimiterTest.java#L39-L50), two immediate requests produce only one Redis call. Advance the test clock by 30 seconds and observe the next Redis attempt. Check which service returned the 429 before tuning the backend budget.

---

Previous · [Per-instance fallback during a Redis outage](rate-limit-fallback.md) · Next · [After-commit broadcasting and duplicate suppression](pubsub-delivery.md)
