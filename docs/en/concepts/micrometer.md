# Micrometer counters and summaries

**English** · [ภาษาไทย](../../th/concepts/micrometer.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Metrics and dashboards

## How many payments completed and how much moved?

Suppose a customer sends 40 THB, retries the same request and then tries to send more than the available balance. Three calls reach the use case. Only one creates a new payment. A business metric should make that distinction visible.

```mermaid
flowchart TD
    N0["First transfer"] --> N1["Commit"] --> N2["Increment count once"]
    N1 --> N3["Record 40 THB once"]
    N4["Replay"] --> N5["Return existing result"]
    N6["Insufficient funds"] --> N7["Roll back"]
```

## How the wallet implements it

[MicrometerWalletMetrics.java · L40–48](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L40-L48)

```java
public MicrometerWalletMetrics(MeterRegistry registry) {
    this.registry = registry;
    this.transfers = Counter.builder("wallet.transfers.completed")
            .description("Transfers committed (idempotent replays excluded)")
            .register(registry);
    this.transferAmount = DistributionSummary.builder("wallet.transfers.amount")
            .description("Committed transfer amounts")
            .baseUnit("THB")
            .register(registry);
```

The meter registry holds a counter for the number of committed transfers and a distribution summary for amounts. Two payments of 20 THB and 50 THB produce a count of two and a recorded total of 70 THB. The total is an operational measurement. The ledger remains the source for exact balances.

[MicrometerWalletMetrics.java · L94–100](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L94-L100)

```java
@Override
public void transferCompleted(BigDecimal amount) {
    afterCommit(() -> {
        transfers.increment();
        transferAmount.record(amount.doubleValue());
    });
}
```

The callback increments the counter and records a numeric sample after commit. The conversion to double is confined here to telemetry. A rollback skips the commit callback. The replay path must also avoid reporting an existing transfer again.

## What to check

Read [the test with a replay and an overdraft](../../../backend/src/test/java/com/example/wallet/WalletMetricsIntegrationTest.java#L47-L59). It compares the counter before and after the calls. Checking the difference lets the test tolerate earlier payments recorded by the same registry.

---

Previous · [Scheduled polling and worker coordination](spring-scheduling.md) · Next · [Gauges and freshness](metric-gauges.md)
