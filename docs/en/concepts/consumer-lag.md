# Kafka consumer lag

**English** · [ภาษาไทย](../../th/concepts/consumer-lag.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Retries and recovery

## Can an inbox be late while the outbox is empty?

Consumer lag describes how far a group’s committed progress trails the end of its partitions. The publisher may already have finished. A backlog of 100 records could mean seconds or minutes depending on how quickly records arrive and how fast the group can process them.

```mermaid
flowchart TD
    N0["Kafka log end"] --> N1["Compare positions"]
    N2["Committed group offsets"] --> N1 --> N3["Lag"]
    N3 --> N4["Check backlog size"]
    N3 --> N5["Check trend over time"]
```

## How the wallet implements it

[dependencies.rules.yml · L58–63](../../../infra/prometheus/monitoring/dependencies.rules.yml#L58-L63)

```yaml
- alert: KafkaConsumerLagHigh
  expr: kafka_consumergroup_lag_sum > 100
  for: 5m
  labels: {severity: warning}
  annotations:
    summary: Consumer lag exceeds 100 records
```

The high-lag rule looks for an exported lag sum above 100 for five minutes. It describes outstanding offsets for the matching series. It cannot identify the age of a specific notification.

[dependencies.rules.yml · L70–75](../../../infra/prometheus/monitoring/dependencies.rules.yml#L70-L75)

```yaml
- alert: KafkaConsumerLagIncreasing
  expr: deriv(kafka_consumergroup_lag_sum[2m]) > 0
  for: 10m
  labels: {severity: warning}
  annotations:
    summary: Consumer lag continues to grow
```

The increasing-lag rule checks whether the slope over two minutes stays positive for ten minutes. A small queue can grow steadily below 100. A large shrinking queue can still trigger the size warning while no longer meeting the growth condition.

## What to check

Compare [the group membership alert](../../../infra/prometheus/monitoring/dependencies.rules.yml#L64-L69) with the lag series. A missing series is inconclusive. Even zero lag cannot rule out [a recovered failure](dead-letter-topics.md) or a disconnected browser.

---

Previous · [Dead-letter inspection and replay](dead-letter-replay.md) · Next · [Redis in the two services](redis-roles.md)
