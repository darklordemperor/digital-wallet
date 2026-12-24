# Atomic Lua scripts and bucket expiry

**English** · [ภาษาไทย](../../th/concepts/redis-lua.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Distributed rate limiting

## What stops two servers spending the last token at the same time?

If two servers read a remaining token separately, both could believe they can spend it. The wallet asks Redis to read, refill, decide and write in one script. Redis executes the script without another client interleaving those operations.

```mermaid
flowchart TD
    N0["One key"] --> N1["Redis clock and hash"] --> N2["Refill up to capacity"]
    N2 --> N3["Token available"] --> N4["Subtract one"] --> N5["Save and expire"]
    N2 --> N6["Too little"] --> N7["Calculate wait"] --> N5
```

## How the wallet implements it

[RedisRateLimiter.java · L41–51](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L41-L51)

```java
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
```

The hash stores tokens and ts. `TIME` supplies one clock to all instances. The script converts the timestamp to microseconds, starts a missing bucket full and adds a fraction of the per-minute capacity for elapsed time. The cap prevents an idle bucket accumulating unlimited credit.

[RedisRateLimiter.java · L52–60](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L52-L60)

```java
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

A successful request consumes one token and returns zero. Otherwise the script rounds up the wait in seconds. Both paths write the updated state and renew a 120,000 ms expiry. This removes idle keys after two minutes. It is separate from the much shorter time until the next token.

## What to check

For three requests per minute, one token takes about 20 seconds to refill. [The Redis test](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterTest.java#L51-L62) checks the returned wait and confirms a positive key lifetime. Waiting two minutes is unnecessary for a normal retry.

---

Previous · [Distributed request budgets](distributed-rate-limiting.md) · Next · [Per-instance fallback during a Redis outage](rate-limit-fallback.md)
