# Debezium outbox event routing

**English** · [ภาษาไทย](../../th/concepts/debezium-event-router.md) · [Languages](../../../README.md)

[README](../../../README.en.md#kafka-and-event-driven-architecture) · [Guide](../concepts.md#after-the-payment) · Publication and change data capture

## Can the same listener read both forms of publication?

The two paths need to agree on the destination, record key, message contents and event identity. The connector applies an outbox transformation to database changes so consumers can keep reading wallet events instead of interpreting database change envelopes.

```mermaid
flowchart TD
    N0["Outbox event type"] --> N1["Topic"]
    N2["Aggregate ID"] --> N3["Kafka key"]
    N4["JSON payload"] --> N5["Record value"]
    N6["Row ID"] --> N7["Event ID header"]
    N8["Stored trace context"] --> N9["Trace header"]
```

## How the wallet implements it

[register.mjs · L23–29](../../../infra/cdc/register.mjs#L23-L29)

```javascript
transforms: 'outbox',
'transforms.outbox.type': 'io.debezium.transforms.outbox.EventRouter',
'transforms.outbox.route.by.field': 'event_type',
'transforms.outbox.route.topic.replacement': '${routedByValue}',
'transforms.outbox.table.field.event.key': 'aggregate_id',
'transforms.outbox.table.field.event.type': 'event_type',
'transforms.outbox.table.fields.additional.placement': 'id:header:X-Event-Id,trace_parent:header:traceparent',
```

The router derives the topic from `event_type` and the key from `aggregate_id`. Additional placement maps the row ID to `X-Event-Id` and the stored context to `traceparent`. The [predicate](../../../infra/cdc/register.mjs#L30-L37) restricts the transformation to the outbox stream, leaving connector heartbeats outside it.

[OutboxEventPublisher.java · L94–106](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java#L94-L106)

```java
private CompletableFuture<?> send(OutboxEvent event) throws Exception {
    ProducerRecord<String, String> record =
            new ProducerRecord<>(event.eventType(), event.aggregateId().toString(), event.payloadJson());
    record.headers().add(EVENT_ID_HEADER, event.id().toString().getBytes(StandardCharsets.UTF_8));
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

The Java publisher uses the same logical fields. It creates a producer span when context is available. The connector forwards the stored parent directly, so the trace can have a different span structure even when consumers see the same event ID.

## What to check

Compare the topic, key, decoded JSON and event ID first. Compare the trace ID separately from the span ID using [the tracing guide](trace-propagation.md). Expecting identical `traceparent` strings would confuse trace continuity with identical spans.

---

Previous · [Kafka Connect and source offsets](kafka-connect.md) · Next · [Listener retries and fixed backoff](kafka-retries.md)
