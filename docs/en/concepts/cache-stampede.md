# Cache stampede risk

**English** · [ภาษาไทย](../../th/concepts/cache-stampede.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Report caching

## Can eight simultaneous requests trigger eight calculations for one report?

A stampede happens when several requests miss the same key before the first result has been saved. Here the requests must address the same wallet and month, for example several tabs or retries from one customer. Different customers normally have different keys.

```mermaid
flowchart TD
    N0["Cold wallet and month"] --> N1["Request A misses"] --> N2["Ledger calculation A"] --> N3["Write report"]
    N0 --> N4["Request B misses"] --> N5["Ledger calculation B"] --> N3
    N3 --> N6["Later hit"]
```

## How the wallet implements it

[MonthlySummaryCache.java · L31–35](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L31-L35)

```java
@Cacheable(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
@Transactional(readOnly = true)
public MonthlySummary get(UUID walletId, BangkokMonth month) {
    return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
}
```

The method uses ordinary `@Cacheable` lookup. There is no synchronized loading option on the annotation and no per-key coordination in this method. Concurrent callers can each reach the ledger before any result becomes visible.

[CacheConfig.java · L56–64](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L56-L64)

```java
// Lettuce writes in the background by default: a read right after a refresh could still see the old entry,
// and a failed write would never reach errorHandler().
RedisCacheWriter writer = RedisCacheWriter.create(
        connectionFactory, RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);
return RedisCacheManager.builder(writer)
        .cacheDefaults(defaults)
        .initialCacheNames(Set.of(MonthlySummaryEviction.CACHE))
        .enableStatistics()
        .build();
```

Immediate writes let the caller observe a completed write or handle a write error. They cannot combine calculations already in flight. A shared Redis manager lets instances reuse a finished value but does not give this method a single loader across instances.

## What to check

In an isolated check using the project cache bean, Redis 8 and a delayed `LedgerTotals` test double, eight synchronized reads of one cold key triggered eight loads. A warm read added zero. A read after a three-second test TTL added one. The delay deliberately forced the reads to overlap. Production throughput was outside this check. A future mitigation could combine concurrent loads per key. Test multiple instances separately before claiming cluster-wide protection.

---

Previous · [Time to live and expiration](cache-ttl.md) · Next · [Bulk eviction after a restore](cache-eviction.md)
