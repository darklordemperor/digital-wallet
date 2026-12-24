# Security filter ordering

**English** · [ภาษาไทย](../../th/concepts/security-filter-chain.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Requests and errors

## Why can the wallet limit transfers per customer before a controller runs?

Spring Security arranges filters in a chain. A filter may enrich the request, pass it along or finish the response early. For a per-user limit, the identity must be available before a budget is selected.

```mermaid
flowchart TD
    N0["Request reaching JWT filter"] --> N1["Read bearer identity"] --> N2["Rate limit filter"]
    N2 --> N3["Budget exhausted"] --> N4["HTTP 429"]
    N2 --> N5["Allowed"] --> N6["Remaining security checks"] --> N7["Controller if authorized"]
```

## How the wallet implements it

[SecurityConfig.java · L105–109](../../../backend/src/main/java/com/example/wallet/config/SecurityConfig.java#L105-L109)

```java
.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
// After JWT parsing so per-user budgets can use the authenticated principal.
.addFilterAfter(
        new RateLimitFilter(rateLimiter, rateLimitProperties, meterRegistry),
        JwtAuthenticationFilter.class);
```

The username and password filter class provides an ordering reference. The configuration places JWT parsing before that position and the budget check after JWT parsing. This lets the limiter read an authenticated principal when one is available.

[RateLimitFilter.java · L47–59](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L47-L59)

```java
Rule rule = ruleFor(request.getRequestURI());
if (rule != null) {
    String key = rule.name + ':' + (rule.perUser ? userKey(request) : "ip:" + request.getRemoteAddr());
    long retryAfter = limiter.tryConsume(key, rule.perMinute);
    if (retryAfter > 0) {
        meterRegistry
                .counter("wallet.ratelimit.rejected", "rule", rule.name)
                .increment();
        writeTooManyRequests(request, response, retryAfter);
        return;
    }
}
filterChain.doFilter(request, response);
```

A matching rule chooses a key and consumes budget. A positive wait time increments a rejection metric and writes a response immediately. Returning here prevents the controller from handling this request. Passing the limiter still leaves authorization checks.

## What to check

Compare the login and transfer rules in [the filter](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java). Follow a rejection in [`RateLimitIntegrationTest`](../../../backend/src/test/java/com/example/wallet/RateLimitIntegrationTest.java). This response originates before MVC [exception handling](exception-handling.md).

---

Previous · [Servlet filters and request context](servlet-filters.md) · Next · [Spring MVC request mapping](spring-mvc.md)
