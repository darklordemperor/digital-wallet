# Grafana Alloy log collection

**English** · [ภาษาไทย](../../th/concepts/alloy.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Related · [Structured logging with ECS](structured-logging.md)

## How do container messages become searchable by service?

A line of text alone may not identify the program that produced it. Alloy discovers Docker containers, attaches useful labels and forwards processed logs to Loki. Labels let an operator narrow a search before examining individual records.

```mermaid
flowchart TD
    N0["Docker containers"] --> N1["Discovery and labels"] --> N2{"Matches a drop rule?"}
    N2 -->|Yes| N3["Discard record"]
    N2 -->|No| N4["Forward to Loki"]
```

## How the wallet implements it

[config.alloy · L16–20](../../../infra/alloy/config.alloy#L16-L20)

```hcl
  rule {
    source_labels = ["__meta_docker_container_label_com_docker_compose_service"]
    target_label  = "service"
  }
}
```

The Compose service name becomes the service label. Docker records also carry project and environment labels. The source forwards entries into a processing stage.

[config.alloy · L31–39](../../../infra/alloy/config.alloy#L31-L39)

```hcl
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

For backend and notification logs, Alloy reads the level from structured JSON. Later stages handle multiline Kafka records and drop certain sensitive patterns. Filtering is a safeguard. Application code must still avoid logging secrets.

## What to check

If a host process produces logs but a Docker query returns nothing, check the collection source and environment label. See [the logging setup](../../observability/p0.md) for the supported paths.

---

Previous · [Prometheus metrics](prometheus.md) · Next · [Loki and request logs](loki.md)
