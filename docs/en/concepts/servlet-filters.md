# Servlet filters and request context

**English** · [ภาษาไทย](../../th/concepts/servlet-filters.md) · [Languages](../../../README.md)

[README](../../../README.en.md#spring-boot-backend) · [Guide](../concepts.md#spring-boot-backend) · Requests and errors

## How does the same reference follow a request through several layers?

A filter can do work before and after handing a request down the chain. The wallet uses this boundary to assign a request ID early enough for downstream logs and responses to share it.

```mermaid
flowchart TD
    N0["Incoming HTTP request"] --> N1["Choose request ID"] --> N2["Set log context and response header"] --> N3["Continue chain"]
    N3 --> N4["Normal return"] --> N5["Remove ID"]
    N3 --> N6["Exception"] --> N5
```

## How the wallet implements it

[RequestIdFilter.java · L15–20](../../../backend/src/main/java/com/example/wallet/shared/config/RequestIdFilter.java#L15-L20)

```java
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-Id";
    public static final String REQUEST_ID_MDC_KEY = "requestId";
```

The component extends `OncePerRequestFilter` and has highest precedence. The header is the public name. The MDC key identifies the entry in the logging context used by code running on this thread.

[RequestIdFilter.java · L25–35](../../../backend/src/main/java/com/example/wallet/shared/config/RequestIdFilter.java#L25-L35)

```java
String incoming = request.getHeader(REQUEST_ID_HEADER);
String requestId = (incoming != null && !incoming.isBlank() && incoming.length() <= 64)
        ? incoming.trim()
        : "req-" + UUID.randomUUID();
MDC.put(REQUEST_ID_MDC_KEY, requestId);
response.setHeader(REQUEST_ID_HEADER, requestId);
try {
    filterChain.doFilter(request, response);
} finally {
    MDC.remove(REQUEST_ID_MDC_KEY);
}
```

A nonblank incoming ID of at most 64 characters is trimmed. Otherwise the filter generates one. The finally block removes the value even if later code throws, so the next request on that thread cannot inherit it.

## What to check

Compare this with [Problem Details](problem-details.md). Trace how the transfer controller reads the same key. A request ID is for correlation and cannot establish the identity of the sender.

---

Previous · [Profiles and startup runners](spring-profiles.md) · Next · [Security filter ordering](security-filter-chain.md)
