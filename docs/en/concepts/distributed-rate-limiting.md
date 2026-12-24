# Distributed request budgets

**English** · [ภาษาไทย](../../th/concepts/distributed-rate-limiting.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Distributed rate limiting

## Does adding another backend double a customer’s limit?

When the load balancer sends two requests to different backends, both need the same count for a shared rule. The Redis limiter uses a common key. The same customer can spend the available capacity through either server, but each request consumes from that one balance of tokens.

```mermaid
flowchart TD
    N0["Backend A"] --> N1["Same Redis bucket"]
    N2["Backend B"] --> N1
    N1 --> N3["Token available"] --> N4["Allow request"]
    N1 --> N5["Empty"] --> N6["Retry after refill"]
```

## How the wallet implements it

[RateLimitFilter.java · L62–69](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L62-L69)

```java
private Rule ruleFor(String path) {
    return switch (path) {
        case "/api/v1/auth/login", "/api/v1/auth/register" -> new Rule("auth", properties.authPerMinute(), false);
        case "/api/v1/auth/refresh", "/api/v1/auth/logout" ->
            new Rule("refresh", properties.refreshPerMinute(), false);
        case "/api/v1/transfers" -> new Rule("transfer", properties.transferPerMinute(), true);
        case "/api/v1/topups" -> new Rule("topup", properties.topupPerMinute(), true);
        case "/api/v1/auth/login/mfa" -> new Rule("auth", properties.authPerMinute(), false);
```

The path selects a rule. Login and registration share an IP budget, while transfer and top-up use separate per-user rules. The [key builder](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L47-L50) combines the rule with the caller identity before the limiter adds its prefix.

[RedisRateLimiterTest.java · L76–96](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterTest.java#L76-L96)

```java
void concurrentCallersFromSeveralInstancesShouldShareOneBudget() throws Exception {
    // Two limiter objects stand in for two backend instances using the same Redis.
    RedisRateLimiter first = limiter(template, new SimpleMeterRegistry());
    RedisRateLimiter second = limiter(template, new SimpleMeterRegistry());
    String key = "transfer:user:" + UUID.randomUUID();
    List<Callable<Long>> calls = new ArrayList<>();
    for (int i = 0; i < 40; i++) {
        RedisRateLimiter limiter = i % 2 == 0 ? first : second;
        calls.add(() -> limiter.tryConsume(key, 10));
    }

    ExecutorService pool = Executors.newFixedThreadPool(8);
    try {
        long allowed = 0;
        for (Future<Long> result : pool.invokeAll(calls)) {
            if (result.get() == 0) {
                allowed++;
            }
        }
        // Exactly the budget passes (the refill during this short test is well under one token).
        assertThat(allowed).isEqualTo(10);
```

Two limiter objects represent separate backend instances sharing Redis. The test splits 40 concurrent calls between them, with one key and capacity ten. Exactly ten pass in the short interval before another token can refill.

## What to check

Compare [the independent key test](../../../backend/src/test/java/com/example/wallet/config/RedisRateLimiterTest.java#L64-L73). Spending the last token for one identity leaves another key untouched. During [local fallback](rate-limit-fallback.md), the same key can instead have separate budgets in different processes.

---

Previous · [Cached object compatibility](cache-serialization.md) · Next · [Atomic Lua scripts and bucket expiry](redis-lua.md)
