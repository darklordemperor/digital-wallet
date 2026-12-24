# Distributed tracing across the outbox and Kafka

**English** · [ภาษาไทย](../../th/concepts/trace-propagation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Distributed tracing

## How can work started after the HTTP response belong to the same trace?

The request thread finishes before a background publisher necessarily runs. The wallet stores a W3C `traceparent` with the event. It carries a version, trace ID, parent span ID and flags across that gap.

```mermaid
flowchart TD
    N0["Request span"] --> N1["Stored traceparent"] --> N2["Outbox publisher"] --> N3["Child producer span"] --> N4["Kafka header"] --> N5["Observed notification listener"]
    N6["Missing or unusable context"] --> N7["Publish without this child span"]
```

## How the wallet implements it

[TraceContextCodec.java · L45–56](../../../backend/src/main/java/com/example/wallet/shared/config/TraceContextCodec.java#L45-L56)

```java
public <T> T runInChildSpan(
        String traceParent, String spanName, BiConsumer<String, String> headerSink, Work<T> body) throws Exception {
    Tracer current = tracer.getIfAvailable();
    Matcher parsed = traceParent == null ? null : W3C.matcher(traceParent);
    if (current == null || parsed == null || !parsed.matches()) {
        return body.run();
    }
    TraceContext parent = current.traceContextBuilder()
            .traceId(parsed.group(1))
            .spanId(parsed.group(2))
            .sampled("01".equals(parsed.group(3)))
            .build();
```

The publisher [passes the saved context](jaeger.md) to the codec. It reconstructs the parent from a matching value. If there is no tracer or the value fails the format check, the work still runs. Telemetry is optional for delivery.

[TraceContextCodec.java · L57–70](../../../backend/src/main/java/com/example/wallet/shared/config/TraceContextCodec.java#L57-L70)

```java
Span span = current.spanBuilder()
        .setParent(parent)
        .name(spanName)
        .kind(Span.Kind.PRODUCER)
        .start();
try (Tracer.SpanInScope ignored = current.withSpan(span)) {
    headerSink.accept(TRACEPARENT, format(span.context()));
    return body.run();
} catch (Exception ex) {
    span.error(ex);
    throw ex;
} finally {
    span.end();
}
```

The producer span has its own ID and keeps the parent trace ID. The codec writes the child context to the outgoing header before running the send operation. An exception marks the span and propagates to the caller. The finally block closes the span.

## What to check

Compare [the stored value and Kafka header](../../../backend/src/test/java/com/example/wallet/TracingPropagationIntegrationTest.java#L138-L153). The test expects the same trace ID and different complete values. The [notification listener](../../../notification-service/src/main/resources/application.yml#L36-L38) enables observation. The header assertion alone cannot verify a visible downstream span in Jaeger.

---

Previous · [Trace sampling and OTLP export](trace-export.md) · Next · [PromQL and recording rules](prometheus-recording-rules.md)
