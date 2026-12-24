# Per-instance fallback during a Redis outage

**English** · [ภาษาไทย](../../th/concepts/rate-limit-fallback.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Distributed rate limiting

## Can a customer still get HTTP 429 while Redis is down?

The wallet continues limiting requests when the shared store is unavailable. Each process keeps its own temporary buckets. With two instances, requests spread across both can consume more than one instance’s allowance. The shared limit becomes less strict until Redis recovers.

```mermaid
flowchart TD
    N0["Request"] --> N1["Can call Redis"]
    N1 --> N2["Success"] --> N3["Shared decision"]
    N1 --> N4["Store error"] --> N5["Local bucket"]
    N0 --> N6["Open circuit"] --> N5
    N5 --> N7["Allow or ask to wait"]
```

## How the wallet implements it

[RedisRateLimiter.java · L122–135](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L122-L135)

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
}
```

A store exception increments the error counter and immediately sends this request to the fallback. The [circuit breaker](circuit-breaker.md) controls whether later requests should try Redis again. Even a single failed call can use a local bucket before the breaker opens.

[RedisRateLimiterCircuitTest.java · L94–104](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterCircuitTest.java#L94-L104)

```java
@Test
void fallbackStillLimitsWhileOpen() {
    redisDown();
    for (int i = 0; i < 3; i++) {
        limiter.tryConsume("warmup:" + i, 30);
    }

    assertThat(limiter.tryConsume("login:ip:1", 2)).isZero();
    assertThat(limiter.tryConsume("login:ip:1", 2)).isZero();
    assertThat(limiter.tryConsume("login:ip:1", 2)).isPositive();
}
```

The test opens the circuit and gives one local identity two tokens. Two calls succeed and the third returns a positive delay. During successful recovery [the backend resets its fallback](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L157-L167) so stale local buckets do not carry into the next outage.

## What to check

Compare the store error count with [fallback decisions](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L107-L118). While the circuit is open, requests can keep using the fallback without generating a Redis error for every call. Inspect the circuit gauge per instance.

---

Previous · [Atomic Lua scripts and bucket expiry](redis-lua.md) · Next · [Notification request limits](notification-limits.md)
