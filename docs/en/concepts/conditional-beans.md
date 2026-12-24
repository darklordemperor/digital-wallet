# Conditional beans

**English** · [ภาษาไทย](../../th/concepts/conditional-beans.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Startup and wiring

## How does one interface select memory or Redis?

The wallet can count requests in this process or use a shared Redis store. Both implementations satisfy `RateLimiter`. A startup property determines which one is available for injection.

```mermaid
flowchart TD
    N0["Rate limit store"] --> N1["Missing or memory"] --> N2["Local bucket"] --> N3["RateLimiter dependency"]
    N0 --> N4["Redis"] --> N5["Redis limiter"] --> N3
    N0 --> N6["Unknown value"] --> N7["Neither condition matches"]
```

## How the wallet implements it

[TokenBucketRateLimiter.java · L17–19](../../../backend/src/main/java/com/example/wallet/config/TokenBucketRateLimiter.java#L17-L19)

```java
@Component
@ConditionalOnProperty(name = "wallet.rate-limit.store", havingValue = "memory", matchIfMissing = true)
public class TokenBucketRateLimiter implements RateLimiter {
```

The memory implementation opts in when the property is absent. Its counters belong to this application instance, so adding another instance creates another set of local counters.

[RedisRateLimiter.java · L31–33](../../../backend/src/main/java/com/example/wallet/config/RedisRateLimiter.java#L31-L33)

```java
@Component
@ConditionalOnProperty(name = "wallet.rate-limit.store", havingValue = "redis")
public class RedisRateLimiter implements RateLimiter {
```

The Redis implementation needs an explicit match. Selecting it is a startup decision. Handling a Redis outage while processing requests is a separate concern covered by the [circuit breaker](circuit-breaker.md).

## What to check

Check the `RateLimiter` parameter in [`SecurityConfig`](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java). With an unrecognized store name and no other bean, Spring cannot satisfy that dependency. A misspelled value differs from an absent property.

---

Previous · [Typed configuration properties](spring-properties.md) · Next · [Profiles and startup runners](spring-profiles.md)
