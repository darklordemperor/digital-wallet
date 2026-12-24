# LogQL and label selection

**English** · [ภาษาไทย](../../th/concepts/logql.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Logs and correlation

## How can a dashboard count messages from one request without indexing every request ID?

A stream label groups log entries. A new combination of labels creates a different stream. A unique label for every request would create many small streams, so the dashboard uses broad labels first and searches the matching lines for IDs.

```mermaid
flowchart TD
    N0["Choose service and level"] --> N1["Filter lines by IDs and keyword"] --> N2["Count over one minute"] --> N3["Group by service"]
```

## How the wallet implements it

[config.alloy · L29–39](../../../infra/alloy/config.alloy#L29-L39)

```hcl
loki.process "wallet" {
  // ECS encodes Java stack traces inside a single JSON line.
  stage.match {
    selector = "{service=~\"backend|notification\"}"
    stage.json {
      expressions = { level = "log.level" }
    }
    stage.labels {
      values = { level = "" }
    }
  }
```

Alloy reads the Java JSON severity and promotes it to a level label. Service and environment narrow the search before Loki examines individual lines. The selected severity can exclude messages from components that have no level label.

[digital-wallet-logs.json · L218–228](../../../infra/grafana/dashboards/digital-wallet-logs.json#L218-L228)

```json
{
  "refId": "A",
  "datasource": {
    "type": "loki",
    "uid": "wallet-loki"
  },
  "expr": "sum by (service) (count_over_time({project=~\".+\",environment=~\"$environment\",service=~\"$service\",level=~\"$level\"} |= ${requestId:doublequote} |= ${traceId:doublequote} |= ${keyword:doublequote} [1m]))",
  "queryType": "range",
  "legendFormat": "{{service}}",
  "maxLines": 300
}
```

The Grafana query uses a selector in braces and line filters for request ID, trace ID and keyword. The one-minute count is summed by service. A single payment can produce several lines, so this panel counts messages rather than completed payments.

## What to check

Start with [the request query](../concepts.md#finding-a-delay). Restrict the time window first and add filters one at a time. Clearing an unrelated keyword can reveal lines previously excluded by the combined filters.

---

Previous · [Structured logging with ECS](structured-logging.md) · Next · [Log filtering and retention](log-retention.md)
