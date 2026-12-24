# Loki and request logs

**English** · [ภาษาไทย](../../th/concepts/loki.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Related · [LogQL and label selection](logql.md)

## How can I find a single request among thousands of lines?

A metric tells you many transfers are slow. A request ID helps find messages about one attempt. Loki first narrows the log streams using labels such as service, then LogQL can extract JSON fields from the selected lines.

```mermaid
flowchart TD
    N0["Backend log"] --> N1["Alloy"] --> N2["Loki"] --> N3["Filter by service"] --> N4["Parse JSON"] --> N5["Match request ID"]
```

## How the wallet implements it

[config.alloy · L55–59](../../../infra/alloy/config.alloy#L55-L59)

```hcl
loki.write "wallet" {
  endpoint {
    url = "http://loki:3100/loki/api/v1/push"
  }
}
```

This writer pushes processed logs to Loki inside the Compose network. In Grafana Explore select Wallet Loki and use `{service="backend"} | json | requestId="replace-with-request-id"` with the request ID from the response.

[loki.yml · L9–15](../../../infra/grafana/provisioning/datasources/loki.yml#L9-L15)

```yaml
jsonData:
  derivedFields:
    - name: TraceID
      matcherRegex: '"traceId"\s*:\s*"([0-9a-f]{32})"'
      datasourceUid: wallet-jaeger
      url: '$${__value.raw}'
      urlDisplayLabel: Open in Jaeger
```

Grafana uses a derived field to extract the trace ID from a matching JSON line. The link sends that value to the Jaeger data source. A request ID finds a request, while a trace ID can connect work across services.

## What to check

Set a narrow time window around the incident. If the service filter returns rows but adding the request ID returns none, inspect the JSON fields and verify the ID. Never paste a bearer token into a query.

---

Previous · [Grafana Alloy log collection](alloy.md) · Next · [Jaeger and distributed tracing](jaeger.md)
