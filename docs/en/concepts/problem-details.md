# Problem Details and request IDs

**English** · [ภาษาไทย](../../th/concepts/problem-details.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · API resilience

## How can support locate an error without asking for a customer's credentials?

The backend uses an RFC 9457 problem response. The HTTP status gives a broad category, the application code identifies the condition, and request and trace identifiers help locate the underlying activity.

```mermaid
flowchart TD
    N0["Domain error"] --> N1["Exception handler"] --> N2["Problem body"]
    N2 --> N3["Code for UI"]
    N2 --> N4["Request ID for logs"]
    N2 --> N5["Trace ID when available"]
```

## How the wallet implements it

[GlobalExceptionHandler.java · L412–426](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L412-L426)

```java
ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, detailMessage);
detail.setType(URI.create(ERROR_TYPE_BASE + slug));
detail.setTitle(title);
detail.setInstance(URI.create(request.getRequestURI()));
detail.setProperty("code", code);
String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
if (requestId != null) {
    detail.setProperty("requestId", requestId);
}
// Set by Micrometer Tracing for the server span; links the error to its distributed trace.
String traceId = MDC.get("traceId");
if (traceId != null && !traceId.isBlank()) {
    detail.setProperty("traceId", traceId);
}
return detail;
```

The builder sets the type, title and request path. It attaches the application code and reads correlation identifiers from the logging context. The trace field depends on tracing context being present.

[GlobalExceptionHandler.java · L396–403](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L396-L403)

```java
private ResponseEntity<ProblemDetail> serviceUnavailable(
        String slug, String detailMessage, String code, long retryAfterSeconds, HttpServletRequest request) {
    ProblemDetail detail =
            buildProblem(HttpStatus.SERVICE_UNAVAILABLE, slug, "Service Unavailable", detailMessage, code, request);
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds))
            .body(detail);
}
```

For temporary unavailability, the handler wraps the same structure in a 503 response with a Retry-After header. The body describes the failure while the header tells the client how long the server asks it to wait.

## What to check

Follow a request ID into [Loki](loki.md) and a trace ID into [Jaeger](jaeger.md). The UI can branch on the stable code without parsing translated human-readable text.

---

Previous · [HTTP timeouts and retry backoff](http-retries.md) · Next · [Kafka retries and dead-letter topics](dead-letter.md)
