# Cache failures and database fallback

**English** · [ภาษาไทย](../../th/concepts/cache-fallback.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Caching

## Can a customer still open a report if Redis is unavailable?

The monthly report cache is an optimization. Ledger data remains in PostgreSQL. The project treats a failed cache read as a reason to compute from the database and records the error for operators.

```mermaid
flowchart TD
    N0["Report request"] --> N1["Redis lookup"]
    N1 --> N2["Cache error"] --> N3["Count error"] --> N4["Query ledger"] --> N5["Return report"]
    N1 --> N6["Cache hit"] --> N5
```

## How the wallet implements it

[CacheConfig.java · L74–84](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L74-L84)

```java
public CacheErrorHandler errorHandler() {
    return new CacheErrorHandler() {
        @Override
        public void handleCacheGetError(RuntimeException ex, Cache cache, Object key) {
            record("get", cache, ex);
        }

        @Override
        public void handleCachePutError(RuntimeException ex, Cache cache, Object key, Object value) {
            record("put", cache, ex);
        }
```

The error handler records cache operations without rethrowing these cache access errors. This allows an uncached read to continue. Failed writes can leave the next read doing the same work again. A database failure still matters.

[MonthlySummaryCacheIntegrationTest.java · L151–161](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L151-L161)

```java
void redisOutageShouldFallBackToTheDatabase() {
    BangkokMonth previous = BangkokMonth.previous(clock);
    User carol = newUser("cache-carol");
    topupInMonth(carol, "42.00", previous);
    double errorsBefore = meterRegistry.get("wallet.cache.errors").counter().count();

    REDIS.stop();

    assertThat(useCase.get(carol.id(), previous.month()).totalIn()).isEqualByComparingTo("42.00");
    assertThat(meterRegistry.get("wallet.cache.errors").counter().count()).isGreaterThan(errorsBefore);
}
```

The integration test creates a closed-month top-up, stops its test Redis container and requests the summary. It verifies both the 42 THB total and an increase in the cache error metric.

## What to check

Compare this with [rate-limit fallback](circuit-breaker.md). The report recomputes authoritative data. The limiter switches to per-instance state. These two Redis outages have different operational consequences.

---

Previous · [Cache refresh, eviction and expiry](cache-invalidation.md) · Next · [Encrypted personal data and lookup indexes](personal-data.md)
