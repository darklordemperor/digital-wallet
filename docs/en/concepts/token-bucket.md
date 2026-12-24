# Token bucket and distributed limits

**English** · [ภาษาไทย](../../th/concepts/token-bucket.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · API resilience

## How can a customer make a short burst of requests and still face a limit?

Imagine a bucket with capacity six and a refill rate of six tokens per minute. Six immediate requests can consume a full bucket. Ten seconds of waiting earns one new token. This example uses a hypothetical capacity.

```mermaid
flowchart TD
    N0["Elapsed time"] --> N1["Refill up to capacity"] --> N2["Check available tokens"]
    N2 --> N3["At least one"] --> N4["Deduct one"] --> N5["Allow"]
    N2 --> N6["Less than one"] --> N7["Calculate wait"]
```

## How the wallet implements it

[TokenBucketRateLimiter.java · L67–77](../../../backend/src/main/java/com/example/wallet/config/TokenBucketRateLimiter.java#L67-L77)

```java
synchronized long tryConsume(int capacity, long now) {
    double refill = (double) (now - lastRefillNanos) * capacity / NANOS_PER_MINUTE;
    tokens = Math.min(capacity, tokens + refill);
    lastRefillNanos = now;
    if (tokens >= 1.0) {
        tokens -= 1.0;
        return 0;
    }
    double secondsUntilToken = (1.0 - tokens) * 60.0 / capacity;
    return Math.max(1, (long) Math.ceil(secondsUntilToken));
}
```

The in-memory implementation synchronizes each bucket. It uses elapsed time to add fractional tokens and caps the result. Rounding the wait up avoids telling a caller to retry before a whole token is available.

[RedisRateLimiter.java · L41–60](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L41-L60)

```lua
local capacity = tonumber(ARGV[1])
local t = redis.call('TIME')
local now = tonumber(t[1]) * 1000000 + tonumber(t[2])
local data = redis.call('HMGET', KEYS[1], 'tokens', 'ts')
local tokens = tonumber(data[1])
local ts = tonumber(data[2])
if tokens == nil or ts == nil then
  tokens = capacity
  ts = now
end
tokens = math.min(capacity, tokens + (now - ts) * capacity / 60000000)
local retry = 0
if tokens >= 1 then
  tokens = tokens - 1
else
  retry = math.max(1, math.ceil((1 - tokens) * 60 / capacity))
end
redis.call('HSET', KEYS[1], 'tokens', tostring(tokens), 'ts', tostring(now))
redis.call('PEXPIRE', KEYS[1], 120000)
return retry
```

The Redis implementation runs the calculation in one Lua script using Redis time. Multiple backend instances update the same bucket without splitting the read and write across separate calls. A bucket expires after two idle minutes.

## What to check

Compare [the Redis configuration path](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L122-L134) with the local method. Two independent local buckets can each spend their own capacity. A shared Redis key gives the instances one budget while Redis is available.

---

Previous · [Rate limiting and HTTP 429](rate-limiting.md) · Next · [Redis circuit breaker and fallback](circuit-breaker.md)
