# Caching closed-month summaries

**English** · [ภาษาไทย](../../th/concepts/caching.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Caching

## Why does a second visit to a past month cost less?

A monthly report summarizes many entries. The wallet can reuse a finished month’s totals. It still resolves the caller’s wallet and verifies the requested month before looking in the cache. Payments continue to use the locked wallet balance.

```mermaid
flowchart TD
    N0["Authenticated user"] --> N1["Resolve own wallet"] --> N2["Check closed Bangkok month"] --> N3["Wallet and month key"]
    N3 --> N4["Hit"] --> N5["Return summary"]
    N3 --> N6["Miss"] --> N7["Compute from ledger"] --> N8["Store summary"] --> N5
```

## How the wallet implements it

[MonthlySummaryUseCase.java · L26–39](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryUseCase.java#L26-L39)

```java
public MonthlySummary get(UUID userId, YearMonth month) {
    return cache.get(ownWalletId(userId), closed(month));
}

public MonthlySummary refresh(UUID userId, YearMonth month) {
    return cache.refresh(ownWalletId(userId), closed(month));
}

/** The wallet always comes from the authenticated user, never from the request, before any cache access. */
private UUID ownWalletId(UUID userId) {
    return walletAccounts
            .findByUserId(userId)
            .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."))
            .id();
```

The authenticated user determines the wallet ID. The [closed-month check](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryUseCase.java#L42-L48) rejects the current or future Bangkok month. Two customers requesting the same calendar month therefore use separate keys.

[MonthlySummaryCache.java · L31–35](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryCache.java#L31-L35)

```java
@Cacheable(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
@Transactional(readOnly = true)
public MonthlySummary get(UUID walletId, BangkokMonth month) {
    return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
}
```

Spring intercepts the call to the cache bean. On a hit it returns the saved summary. On a miss the method computes from ledger totals. Separating the bean from the calling use case ensures the call passes through the Spring proxy.

## What to check

Read [the wallet isolation test](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L90). A [cache-aside hit](cache-aside.md) saves the aggregation while retaining the ownership lookup. See [TTL](cache-ttl.md) for the difference between memory and Redis expiry. A cached report is never the available balance used by [the transfer check](concurrency.md).

---

Previous · [Kafka retries and dead-letter topics](dead-letter.md) · Next · [Cache refresh, eviction and expiry](cache-invalidation.md)
