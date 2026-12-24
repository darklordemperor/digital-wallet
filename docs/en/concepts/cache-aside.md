# Cache-aside reads

**English** · [ภาษาไทย](../../th/concepts/cache-aside.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Report caching

## What work does the second report request avoid?

On a cache miss, the application loads a report from the ledger and saves the result for later. On a hit, Spring can return that result without repeating the calculation. The source data remains in PostgreSQL. This pattern is called cache-aside.

```mermaid
flowchart TD
    N0["Validate owner and period"] --> N1["Look up summary"]
    N1 --> N2["Hit"] --> N3["Return saved report"]
    N1 --> N4["Miss"] --> N5["Aggregate ledger"] --> N6["Store result"] --> N7["Return computed report"]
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

Spring intercepts a call to this separate bean. On a miss the method builds the report using [the ledger totals](../../../backend/src/main/java/com/example/wallet/reporting/domain/model/MonthlySummary.java#L26-L30). On a hit the intercepted method body can be skipped. Calling a cached method directly inside its own class would bypass the [Spring proxy](spring-proxies.md).

[MonthlySummaryCacheIntegrationTest.java · L104–108](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L104-L108)

```java
// A row added behind the cache's back is not seen until a refresh: proof the second read was a hit.
topupInMonth(alice, "50.00", previous);
assertThat(useCase.get(alice.id(), month).totalIn()).isEqualByComparingTo("100.00");
assertThat(useCase.refresh(alice.id(), month).totalIn()).isEqualByComparingTo("150.00");
assertThat(useCase.get(alice.id(), month).totalIn()).isEqualByComparingTo("150.00");
```

The test starts with a cached 100 THB report. It adds 50 THB to the historical ledger behind the cache. A normal read still returns 100. An explicit refresh recalculates 150 and the following read returns the updated value.

## What to check

Compare [the ownership lookup](redis-keys.md) with the aggregation. A cache hit saves one part of the work. The transfer use case still reads and locks the actual wallet balance before spending money.

---

Previous · [Redis keys and wallet isolation](redis-keys.md) · Next · [Time to live and expiration](cache-ttl.md)
