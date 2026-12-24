# Redis keys and wallet isolation

**English** · [ภาษาไทย](../../th/concepts/redis-keys.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Redis configuration

## Why do two customers requesting the same month get different reports?

A cache key is the address of a saved result. A month alone would put every customer in the same slot. The application finds the caller’s wallet first, then combines its ID with the month. Ownership checks still run when the report is already cached.

```mermaid
flowchart TD
    N0["Authenticated user"] --> N1["Resolve wallet ID"] --> N2["Build report key"]
    N3["Closed Bangkok month"] --> N2 --> N4["Look up that wallet and month"]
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

Both get and refresh resolve the wallet through the authenticated user. A missing wallet raises an error before the cache lookup. The [period check](../../../backend/src/main/java/com/example/wallet/reporting/application/usecase/MonthlySummaryUseCase.java#L42-L48) rejects the current and future Bangkok months.

[MonthlySummaryCacheIntegrationTest.java · L97–102](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L97-L102)

```java
MonthlySummary first = useCase.get(alice.id(), month);
assertThat(first.totalIn()).isEqualByComparingTo("100.00");
assertThat(first.topups()).isEqualByComparingTo("100.00");
String key = "wallet:cache:monthlySummary::" + aliceWallet.id() + ":" + month;
assertThat(redis.hasKey(key)).isTrue();
assertThat(redis.getExpire(key)).isBetween(1L, 600L);
```

The full key combines the wallet cache prefix, the `monthlySummary` cache name, the wallet UUID and the year-month. A different wallet or period produces another entry. The test also checks that Redis assigned a lifetime.

## What to check

Follow [the second customer in the test](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L110-L114). Bob receives his own zero total. Compare the report key with the backend `ratelimit:` prefix and the `notification:live` channel. A channel is a destination for broadcasts, so a key lookup cannot retrieve its past messages.

---

Previous · [Redis in the two services](redis-roles.md) · Next · [Cache-aside reads](cache-aside.md)
