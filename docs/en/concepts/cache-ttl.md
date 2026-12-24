# Time to live and expiration

**English** · [ภาษาไทย](../../th/concepts/cache-ttl.md) · [Languages](../../../README.md)

[README](../../../README.en.md#redis-and-caching) · [Guide](../concepts.md#redis-and-caching) · Report caching

## How long can a saved monthly report survive?

Time to live, or TTL, sets a lifetime on a stored value. For a report written at 09:00 with the default Redis setting, the entry is due to expire at 15:00 unless replaced or removed sooner. Expiration makes the next read responsible for loading the report again.

```mermaid
flowchart TD
    N0["Write report at 09:00"] --> N1["Six hour lifetime"] --> N2["Expire at 15:00"] --> N3["Next read misses"] --> N4["Recalculate"]
    N5["Refresh at noon"] --> N6["New lifetime from noon"]
```

## How the wallet implements it

[application.yml · L155–158](../../../backend/src/main/resources/application.yml#L155-L158)

```yaml
cache:
  # Report cache (monthly summaries): memory = per instance, redis = shared (needs spring.data.redis.*).
  store: ${CACHE_STORE:memory}
  ttl: ${CACHE_TTL:PT6H}
```

The backend configures `PT6H`, an ISO 8601 duration of six hours. This is a report cache setting. The integration test [overrides it with `PT10M`](../../../backend/src/test/java/com/example/wallet/MonthlySummaryCacheIntegrationTest.java#L42-L49), explaining why its assertion uses a 600-second upper bound.

[CacheConfig.java · L48–55](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L48-L55)

```java
@Bean
@ConditionalOnProperty(name = "wallet.cache.store", havingValue = "redis")
CacheManager redisCacheManager(
        RedisConnectionFactory connectionFactory, @Value("${wallet.cache.ttl:PT6H}") Duration ttl) {
    RedisCacheConfiguration defaults = RedisCacheConfiguration.defaultCacheConfig()
            .prefixCacheNameWith("wallet:cache:")
            .entryTtl(ttl)
            .disableCachingNullValues();
```

The Redis manager applies `entryTtl` to writes. This configuration does not opt into extending the lifetime on every read. The [memory manager](../../../backend/src/main/java/com/example/wallet/config/CacheConfig.java#L67-L71) uses a concurrent map and has no equivalent expiry here.

## What to check

Compare a normal hit with [an explicit refresh](cache-invalidation.md). Then compare [the bucket lifetime](redis-lua.md), which is reset on each rate check. Six hours and two minutes belong to different Redis data.

---

Previous · [Cache-aside reads](cache-aside.md) · Next · [Cache stampede risk](cache-stampede.md)
