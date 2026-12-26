# Bulk eviction after a restore

**English** · [ภาษาไทย](../../th/concepts/cache-eviction.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Report caching

## What if the database goes back in time but Redis still has newer reports?

A database restore can change many historical totals at once. A cache hit can still return a result calculated before the restore. Operators have a way to invalidate the entire monthly report cache when the affected keys are unknown.

```mermaid
flowchart TD
    N0["Restore changes history"] --> N1["Old summaries may remain"] --> N2["Admin clears summary cache"] --> N3["Next reads miss"] --> N4["Rebuild from restored ledger"]
```

## How the wallet implements it

[AdminController.java · L103–108](../../../backend/src/main/java/com/example/wallet/admin/adapter/in/web/AdminController.java#L103-L108)

```java
@DeleteMapping("/caches/monthly-summary")
@ResponseStatus(HttpStatus.NO_CONTENT)
@Operation(summary = "Drop all cached monthly summaries (e.g. after a database restore)")
public void evictMonthlySummaries() {
    monthlySummaryEviction.evictAll();
}
```

The administrative endpoint delegates to the monthly summary eviction interface. Its normal response has no body. This operation covers every cached wallet and month in the selected cache. It does not flush unrelated rate-limit keys or edit ledger rows.

[MonthlySummaryCache.java · L44–49](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L44-L49)

```java
@Override
// beforeInvocation: Spring then calls Cache.invalidate() (immediate) instead of clear(), which may be deferred.
@CacheEvict(cacheNames = CACHE, allEntries = true, beforeInvocation = true)
public void evictAll() {
    // annotation-only
}
```

The annotation invalidates all entries before the empty method body runs. With a shared Redis cache, instances point at the same entries. With local memory, clearing one process does not invalidate another process’s map.

## What to check

Compare [refreshing one report](cache-invalidation.md) with a full clear. Review [cache errors](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L86-L95) because a handled clear failure may leave stale values. Check known restored totals and allow for a wave of [cold reads](cache-stampede.md).

---

Previous · [Cache stampede risk](cache-stampede.md) · Next · [Cached object compatibility](cache-serialization.md)
