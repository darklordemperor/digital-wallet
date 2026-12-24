# Request IDs and trace IDs

**English** · [ภาษาไทย](../../th/concepts/trace-correlation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Distributed tracing

## Which reference should support use to investigate an error?

A request ID helps locate a particular HTTP exchange in logs. A trace ID groups work across multiple timed operations called spans. A customer reporting an error can share a reference without copying the whole request.

```mermaid
flowchart TD
    N0["Active server span"] --> N1["Trace ID"] --> N2["Response header"]
    N1 --> N3["Problem response"]
    N4["Request ID"] --> N5["Find logs"] --> N1
    N1 --> N6["Search Jaeger when exported"]
```

## How the wallet implements it

[TraceIdResponseFilter.java · L35–43](../../../backend/src/main/java/com/example/wallet/config/TraceIdResponseFilter.java#L35-L43)

```java
@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
        throws ServletException, IOException {
    String traceId = traceContextCodec.currentTraceId();
    if (traceId != null) {
        response.setHeader(TRACE_ID_HEADER, traceId);
    }
    chain.doFilter(request, response);
}
```

The filter reads the current trace before continuing down the chain. It only adds the header when a trace exists. The [request ID filter](servlet-filters.md) separately handles `X-Request-Id`. Neither value is an authentication credential or a payment retry key.

[TracingPropagationIntegrationTest.java · L93–97](../../../backend/src/test/java/com/example/wallet/TracingPropagationIntegrationTest.java#L93-L97)

```java
    String headerTraceId = result.getResponse().getHeader("X-Trace-Id");
    assertThat(headerTraceId).matches(HEX32);
    JsonNode problem = objectMapper.readTree(result.getResponse().getContentAsString());
    assertThat(problem.get("traceId").asText()).isEqualTo(headerTraceId);
}
```

The integration test submits an invalid transaction type. It expects the trace ID in the HTTP header to match the problem body. That establishes correlation at the response boundary without needing a running trace viewer.

## What to check

Compare the two response headers on an API error. Search [Loki](loki.md) for the request ID first. If a trace link has no results, check [sampling and export](trace-export.md) before attributing it to a missing payment.

---

Previous · [Log filtering and retention](log-retention.md) · Next · [Trace sampling and OTLP export](trace-export.md)
