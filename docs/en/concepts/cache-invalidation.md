# Cache refresh, eviction and expiry

**English** · [ภาษาไทย](../../th/concepts/cache-invalidation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Caching

## How can an old report be recomputed after a correction?

A past month normally stays fixed. A data repair outside the application may still change the ledger. The project offers a targeted refresh for one wallet and month and a wider eviction for the summary cache.

```mermaid
flowchart TD
    N0["One corrected report"] --> N1["Refresh one key"] --> N2["Compute and replace"]
    N3["Many affected reports"] --> N4["Evict all summaries"] --> N5["Next read recomputes"]
    N6["Redis TTL expires"] --> N5
```

## How the wallet implements it

[MonthlySummaryCache.java · L37–49](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L37-L49)

```java
/** Recomputes from the ledger and overwrites the cached entry. */
@CachePut(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
@Transactional(readOnly = true)
public MonthlySummary refresh(UUID walletId, BangkokMonth month) {
    return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
}

@Override
// beforeInvocation: Spring then calls Cache.invalidate() (immediate) instead of clear(), which may be deferred.
@CacheEvict(cacheNames = CACHE, allEntries = true, beforeInvocation = true)
public void evictAll() {
    // annotation-only
}
```

CachePut runs the computation and replaces one value even when that key exists. CacheEvict with allEntries clears the named cache before invocation. The next ordinary read repopulates only the requested entry.

[CacheConfig.java · L50–59](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L50-L59)

```java
CacheManager redisCacheManager(
        RedisConnectionFactory connectionFactory, @Value("${wallet.cache.ttl:PT6H}") Duration ttl) {
    RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
            .prefixCacheNameWith("wallet:cache:")
            .entryTtl(ttl)
            .disableCachingNullValues();
    // Lettuce writes in the background by default: a read right after a refresh could still see the old entry,
    // and a failed write would never reach errorHandler().
    RedisCacheWriter writer = RedisCacheWriter.create(
            connectionFactory, RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);
```

Redis keys use a prefix and configured lifetime, with a six-hour default in this bean. The writer requests immediate writes so a refresh is visible on a following read. The [in-memory manager](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L67-L71) uses a separate map and does not inherit the Redis TTL.

## What to check

Compare the timestamp of a normal repeated read with an explicit refresh in [the cache tests](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java). A [bulk eviction](cache-eviction.md) can increase database work. If several requests miss the same key together, the [cache stampede example](cache-stampede.md) shows why they can repeat the calculation.

---

Previous · [Caching closed-month summaries](caching.md) · Next · [Cache failures and database fallback](cache-fallback.md)
