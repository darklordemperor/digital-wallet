# Redis memory pressure and eviction

**English** · [ภาษาไทย](../../th/concepts/redis-monitoring.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Live updates and operations

## How can a report disappear before its TTL ends?

A key can expire normally, be cleared by the application or be evicted under memory pressure when the Redis policy allows it. Those causes lead to different investigations. The monitoring overlay exposes Redis measurements through an exporter.

```mermaid
flowchart TD
    N0["Exporter"] --> N1["Memory use versus configured limit"] --> N2["High usage warning"]
    N0 --> N3["Increase in evicted keys"] --> N4["Eviction warning"]
    N5["Missing report"] --> N6["Check expiry and manual clears"]
```

## How the wallet implements it

[dependencies.rules.yml · L84–89](../../../infra/prometheus/monitoring/dependencies.rules.yml#L84-L89)

```yaml
- alert: RedisHighMemoryUsage
  expr: redis_memory_used_bytes / (redis_memory_max_bytes > 0) > 0.8
  for: 5m
  labels: {severity: warning}
  annotations:
    summary: Redis exceeds 80% of configured maxmemory
```

The high-memory expression only evaluates a ratio when the configured maximum is positive. Usage above 80% for five minutes triggers a warning. If `maxmemory` is zero, the absence of this alert gives no assurance that the host has free memory.

[dependencies.rules.yml · L90–94](../../../infra/prometheus/monitoring/dependencies.rules.yml#L90-L94)

```yaml
- alert: RedisEvictionsDetected
  expr: increase(redis_evicted_keys_total[5m]) > 0
  labels: {severity: warning}
  annotations:
    summary: Redis evicted keys in the last five minutes
```

The second rule checks whether Redis reported any evicted keys in the last five minutes. This is a server-level count. It cannot identify which report or bucket disappeared. A routine TTL expiry does not count as a memory eviction.

## What to check

Open [the Redis dashboard](../../../infra/grafana/dashboards/digital-wallet-redis.json) and [the eviction runbook](../../observability/runbook.md#redisevictionsdetected). Check the effective memory limit and eviction policy before interpreting the counters. The Compose service does not explicitly set either option.

---

Previous · [Pub/Sub reconnects and missed updates](pubsub-recovery.md) · [Back to the payment story](../concepts.md)
