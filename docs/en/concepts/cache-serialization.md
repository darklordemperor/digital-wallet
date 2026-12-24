# Cached object compatibility

**English** · [ภาษาไทย](../../th/concepts/cache-serialization.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Report caching

## Why might the first report read after an upgrade be slower?

The cache stores a serialized Java report. Its bytes can outlive the version of the code that wrote it. Moving the report class can leave entries that the new application cannot read even though Redis is healthy.

```mermaid
flowchart TD
    N0["Old serialized class"] --> N1["Read fails"] --> N2["Record cache error"] --> N3["Load from ledger"] --> N4["Replace entry"] --> N5["Next read succeeds"]
```

## How the wallet implements it

[MonthlySummary.java · L16–24](../../../backend/src/main/java/com/example/wallet/reporting/domain/model/MonthlySummary.java#L16-L24)

```java
public record MonthlySummary(
        UUID walletId,
        YearMonth month,
        BigDecimal totalIn,
        BigDecimal totalOut,
        BigDecimal topups,
        long entryCount,
        Instant computedAt)
        implements Serializable {
```

The report implements `Serializable` and includes the wallet, month, totals, entry count and computation time. The cache is disposable because the same report can be rebuilt from the ledger. A change to the stored class identity can make older bytes unusable.

[MonthlySummaryCacheIntegrationTest.java · L132–146](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L132-L146)

```java
byte[] key =
        ("wallet:cache:monthlySummary::" + walletId + ":" + previous.month()).getBytes(StandardCharsets.UTF_8);
byte[] oldEntry = serializedAs(current, "com.example.wallet.domain.model.MonthlySummary");
redis.execute((RedisCallback<Boolean>)
        connection -> connection.stringCommands().set(key, oldEntry));
double errorsBefore = meterRegistry.get("wallet.cache.errors").counter().count();

assertThat(useCase.get(dave.id(), previous.month()).totalIn()).isEqualByComparingTo("70.00");
double errorsAfterFirstRead =
        meterRegistry.get("wallet.cache.errors").counter().count();
assertThat(errorsAfterFirstRead).isGreaterThan(errorsBefore);

// The first read replaced the entry, so the next one is a normal hit.
assertThat(useCase.get(dave.id(), previous.month()).totalIn()).isEqualByComparingTo("70.00");
assertThat(meterRegistry.get("wallet.cache.errors").counter().count()).isEqualTo(errorsAfterFirstRead);
```

The integration test writes an entry with the former Java class name. The next request recovers the 70 THB total and increases the error counter. A second read gets the same total without another cache error, evidence that the entry was replaced.

## What to check

Compare a one-time error after deployment with repeated errors on every read. The [cache fallback](cache-fallback.md) can return a correct report even when the replacement write fails. Check error counts as well as response status.

---

Previous · [Bulk eviction after a restore](cache-eviction.md) · Next · [Distributed request budgets](distributed-rate-limiting.md)
