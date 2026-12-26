# Trace sampling and OTLP export

**English** · [ภาษาไทย](../../th/concepts/trace-export.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Distributed tracing

## Why does a response have a trace ID when Jaeger is empty?

An application can carry a trace ID, decide which spans to record and decide where to send recorded spans. These are separate steps. OTLP is the protocol the wallet uses to send trace data to a collector.

```mermaid
flowchart TD
    N0["Request context"] --> N1["Sampling decision"] --> N2["Recorded spans"]
    N2 --> N3["Export enabled"] --> N4["OTLP endpoint"] --> N5["Jaeger"]
    N2 --> N6["Export disabled"] --> N7["No remote copy"]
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

The application defaults to a sampling probability of 1.0 and disabled trace export. The default endpoint uses localhost for a host-run backend. A sampling probability controls selection and cannot enable the exporter by itself.

[docker-compose.yml · L158–160](../../../docker-compose.yml#L158-L160)

```yaml
# Distributed tracing: set TRACING_EXPORT_ENABLED=true with --profile observability to send spans to Jaeger.
TRACING_EXPORT_ENABLED: ${TRACING_EXPORT_ENABLED:-false}
OTLP_TRACING_ENDPOINT: ${OTLP_TRACING_ENDPOINT:-http://jaeger:4318/v1/traces}
```

Compose supplies a network address using the Jaeger service name. Trace export still defaults to false. The [notification container](../../../docker-compose.yml#L159-L160) has its own matching settings. The Jaeger UI port serves people browsing traces and the OTLP port accepts span data.

## What to check

Check the observability profile, both processes’ export settings and endpoint reachability in [the tracing walkthrough](../../observability/p1.md). The [metrics exporter setting](../../../backend/src/main/resources/application.yml#L83-L87) keeps metrics on Prometheus scraping independently.

---

Previous · [Request IDs and trace IDs](trace-correlation.md) · Next · [Distributed tracing across the outbox and Kafka](trace-propagation.md)
