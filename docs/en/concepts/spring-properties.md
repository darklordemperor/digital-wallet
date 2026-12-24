# Typed configuration properties

**English** · [ภาษาไทย](../../th/concepts/spring-properties.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Startup and wiring

## How does a setting become a request budget?

The application groups related limits in one record. Spring binds external settings to its fields during startup. A configuration mistake can surface before a customer sends a request.

```mermaid
flowchart TD
    N0["External settings"] --> N1["Bind rate limit record"]
    N2["Missing values"] --> N3["Use defaults"] --> N1
    N1 --> N4["Positive budgets"] --> N5["Security configuration"]
    N1 --> N6["Zero or negative"] --> N7["Reject configuration"]
```

## How the wallet implements it

[RateLimitProperties.java · L7–19](../../../backend/src/main/java/com/example/wallet/config/RateLimitProperties.java#L7-L19)

```java
@ConfigurationProperties(prefix = "wallet.rate-limit")
public record RateLimitProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("10") int authPerMinute,
        @DefaultValue("30") int refreshPerMinute,
        @DefaultValue("30") int transferPerMinute,
        @DefaultValue("30") int topupPerMinute) {

    public RateLimitProperties {
        if (authPerMinute < 1 || refreshPerMinute < 1 || transferPerMinute < 1 || topupPerMinute < 1) {
            throw new IllegalStateException("wallet.rate-limit.* budgets must be at least 1 per minute");
        }
    }
```

The prefix groups the settings. Absent values have defaults, including ten authentication requests per minute. The compact constructor checks every numeric budget, even when enabled is false.

[SecurityConfig.java · L38–45](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L38-L45)

```java
@Configuration
@EnableConfigurationProperties({
    JwtProperties.class,
    RateLimitProperties.class,
    BankCatalogProperties.class,
    PaymentGatewayProperties.class
})
public class SecurityConfig {
```

`@EnableConfigurationProperties` registers the record alongside other settings. The security configuration can then request the typed object when building the filter chain. The effective values may come from environment overrides.

## What to check

Trace `transferPerMinute` into [`RateLimitFilter`](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java). Compare a missing value with an explicit zero. Only the missing value takes the default.

---

Previous · [Bean lifecycle and shutdown](bean-lifecycle.md) · Next · [Conditional beans](conditional-beans.md)
