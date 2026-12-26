# Rate limiting and HTTP 429

**English** · [ภาษาไทย](../../th/concepts/rate-limiting.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · API resilience

## Why can a valid request be asked to wait?

The backend budgets requests by operation. Several customers on the same network may share an address, while a single customer can use several devices. The rule decides which identity the limiter uses.

```mermaid
flowchart TD
    N0["Request"] --> N1["Match path"]
    N1 --> N2["No rule"] --> N3["Continue"]
    N1 --> N4["Build rule and identity key"] --> N5["Consume token"]
    N5 --> N6["Available"] --> N3
    N5 --> N7["Wait required"] --> N8["HTTP 429"]
```

## How the wallet implements it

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

The filter combines the rule name with an address or user key. Login, registration, passkeys and links from emails share an auth budget. The address is the one that nginx saw; what a caller writes into `X-Forwarded-For` does not count. Transfer and top-up requests have separate per-user rules. The [rule table](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L62-L79) defines the covered paths.

[RateLimitFilter.java · L98–104](../../../backend/src/main/java/com/example/wallet/config/RateLimitFilter.java#L98-L104)

```java
private static void writeTooManyRequests(HttpServletRequest request, HttpServletResponse response, long retryAfter)
        throws IOException {
    response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
    response.setHeader(HttpHeaders.RETRY_AFTER, Long.toString(retryAfter));
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
```

A rejected request returns a delay in seconds through Retry-After and a problem response. The filter exits before calling the controller. The counter records the rule name so operators can see which budget was exhausted.

## What to check

Compare this with [account lockout](account-lockout.md) and [daily limits](daily-limits.md). A 429 describes request frequency. A daily limit concerns the total THB sent, even if each payment was minutes apart.

---

Previous · [Sharing refresh requests across tabs](refresh-coordination.md) · Next · [Token bucket and distributed limits](token-bucket.md)
