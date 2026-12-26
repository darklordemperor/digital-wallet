# Gauges and freshness

**English** · [ภาษาไทย](../../th/concepts/metric-gauges.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Metrics and dashboards

## Does a zero mean the ledger is healthy?

A gauge reports a value that can rise or fall. A reconciliation checks whether stored balances agree with ledger entries. The last reported result and the time it was measured answer different questions.

```mermaid
flowchart TD
    N0["Process starts"] --> N1["Unknown result"]
    N2["Reconciliation runs"] --> N3["Mismatch count"]
    N2 --> N4["Completion time"]
    N3 --> N5["Interpret together"]
    N4 --> N5
```

## How the wallet implements it

[MicrometerWalletMetrics.java · L56–61](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L56-L61)

```java
// -1 until the first run, so "never ran" is distinguishable from "consistent".
this.reconciliationMismatches = new AtomicLong(-1);
this.reconciliationLastRun = new AtomicLong(0);
Gauge.builder("wallet.reconciliation.mismatch.count", reconciliationMismatches, AtomicLong::get)
        .description("Wallets whose balance differs from their ledger at the last reconciliation (-1: not run)")
        .register(registry);
```

The mismatch gauge starts at -1. This special value distinguishes a process that has no result yet from one that finished checking and found zero discrepancies. A positive number counts affected wallets at the last check.

[MicrometerWalletMetrics.java · L67–70](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/metrics/MicrometerWalletMetrics.java#L67-L70)

```java
Gauge.builder("wallet.reconciliation.last.run", reconciliationLastRun, AtomicLong::get)
        .description("Epoch seconds of the last completed reconciliation")
        .baseUnit("seconds")
        .register(registry);
```

The second gauge reports the completion time in epoch seconds. Subtracting it from the current time gives the age of the result after the first run. A process restart resets these in-memory readings.

## What to check

Compare a recent zero with yesterday’s zero and a last-run value of zero. Only the first is fresh evidence. Follow the [reconciliation guide](reconciliation.md) to see what the job actually compares.

---

Previous · [Micrometer counters and summaries](micrometer.md) · Next · [Prometheus target discovery](prometheus-discovery.md)
