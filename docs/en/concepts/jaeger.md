# Jaeger and distributed tracing

**English** · [ภาษาไทย](../../th/concepts/jaeger.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Related · [Distributed tracing across the outbox and Kafka](trace-propagation.md)

## Where did this payment spend time?

A trace connects timed operations called spans. A payment can finish its HTTP response before the notification handler even starts. Linking the outbox operation to the initiating request lets the reviewer see that separation.

```mermaid
flowchart TD
    N0["HTTP request"] --> N1["Trace context stored with event"] --> N2["Outbox child span"] --> N3["Kafka headers"] --> N4["Consumer span"]
    N2 --> N5["Jaeger"]
    N4 --> N5
```

## How the wallet implements it

[application.yml · L71–82](../../../backend/src/main/resources/application.yml#L71-L82)

```yaml
tracing:
  sampling:
    # Share of requests traced end to end (HTTP -> outbox -> Kafka consumers). Lower it under heavy load.
    probability: ${TRACING_SAMPLING_PROBABILITY:1.0}
  export:
    # Off unless a collector is running (docker compose --profile observability starts Jaeger on :16686).
    enabled: ${TRACING_EXPORT_ENABLED:false}
opentelemetry:
  tracing:
    export:
      otlp:
        endpoint: ${OTLP_TRACING_ENDPOINT:http://localhost:4318/v1/traces}
```

Sampling decides which requests are traced. Export is separately controlled and defaults to disabled here. A running Jaeger container alone does not turn on application export.

[OutboxEventPublisher.java · L98–106](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L98-L106)

```java
// Continue the trace of the request that wrote the row (span "outbox publish" + traceparent header).
return traceContextCodec.runInChildSpan(
        event.traceParent(),
        "outbox publish " + event.eventType(),
        (key, value) -> record.headers().add(key, value.getBytes(StandardCharsets.UTF_8)),
        () -> {
            log.info("Sending outbox event to {}", record.topic());
            return kafkaTemplate.send(record);
        });
```

The publisher starts a child span using the saved parent and injects context into the outgoing record. The span encloses the asynchronous send call. A broker confirmation may occur later, outside that call.

## What to check

Follow [the trace verification steps](../../observability/p1.md). Compare request duration with the gap before the outbox span. A missing trace can also reflect sampling, disabled export or a restarted local Jaeger instance.

---

Previous · [Loki and request logs](loki.md) · Next · [Grafana dashboards and Explore](grafana.md)
