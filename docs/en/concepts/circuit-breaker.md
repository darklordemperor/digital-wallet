# Redis circuit breaker and fallback

**English** · [ภาษาไทย](../../th/concepts/circuit-breaker.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · API resilience

## Will every request wait for a failing Redis server?

When Redis rate limiting fails, the application still makes a decision using a local token bucket. After consecutive errors it temporarily stops calling Redis. This protects request latency while the dependency recovers.

```mermaid
flowchart TD
    N0["Closed and using Redis"] --> N1["Failure threshold reached"] --> N2["Open and using local bucket"] --> N3["Cooldown ends"] --> N4["One probe"]
    N4 --> N5["Success"] --> N0
    N4 --> N6["Failure"] --> N2
```

## How the wallet implements it

[RedisRateLimiter.java · L122–134](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L122-L134)

```java
public long tryConsume(String key, int perMinute) {
    if (!shouldCallRedis()) {
        return useFallback(key, perMinute);
    }
    try {
        Long retryAfter = redis.execute(SCRIPT, List.of(KEY_PREFIX + key), Integer.toString(perMinute));
        onSuccess();
        return retryAfter == null ? 0 : retryAfter;
    } catch (DataAccessException ex) {
        errors.increment();
        onFailure(ex);
        return useFallback(key, perMinute);
    }
```

When the circuit is open, the method immediately uses the local limiter. A data-access failure also triggers that fallback and records the failure. A local decision cannot enforce one combined budget across several servers.

[RedisRateLimiter.java · L144–155](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L144-L155)

```java
    synchronized (lock) {
        if (state == CircuitState.CLOSED) {
            return true;
        }
        if (state == CircuitState.OPEN && nanoTime.getAsLong() - openedAtNanos >= openNanos) {
            // Let exactly one caller probe Redis; everyone else stays on the fallback meanwhile.
            state = CircuitState.HALF_OPEN;
            return true;
        }
        return false;
    }
}
```

The synchronization allows just one caller to enter the half-open state after the cooldown. Other callers continue locally. The [constructor defaults](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L87-L89) are three consecutive failures and a 30-second open period. Deployment settings can override them.

## What to check

Read [the circuit tests](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterCircuitTest.java). They distinguish a single error, an open circuit, successful recovery and a failed probe. The [notification limiter](notification-limits.md) pauses after its first Redis failure. The monthly report cache has its own [database fallback](cache-fallback.md).

---

Previous · [Token bucket and distributed limits](token-bucket.md) · Next · [HTTP timeouts and retry backoff](http-retries.md)
