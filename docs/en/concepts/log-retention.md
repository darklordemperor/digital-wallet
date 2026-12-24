# Log filtering and retention

**English** · [ภาษาไทย](../../th/concepts/log-retention.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Logs and correlation

## Why might a request be missing from Loki?

A message must be emitted, collected and kept long enough to appear in a search. A line visible in a container can disappear before indexing. An older entry may already be outside the configured retention window.

```mermaid
flowchart TD
    N0["Container line"] --> N1["Alloy filter"]
    N1 --> N2["Pattern matches"] --> N3["Drop entire line"]
    N1 --> N4["Pass"] --> N5["Loki storage"] --> N6["Compactor applies retention"]
```

## How the wallet implements it

[config.alloy · L48–53](../../../infra/alloy/config.alloy#L48-L53)

```hcl
  // Suppress credentials, SQL statement dumps and raw proxy error URLs.
  stage.drop {
    expression = "(?i)(authorization|cookie|bearer |password|secret|token|encryption.key|api.key|private.key|request.body|statement:|parameters:|[?][^ ]*=|eyJ[A-Za-z0-9_-]+\\.)"
  }
  forward_to = [loki.write.wallet.receiver]
}
```

The drop stage suppresses entire lines matching patterns for credentials, SQL dumps or query strings. It can discard an innocent line containing a matching word. The rule only affects forwarding from this collector. Application code still needs to keep sensitive values out of the original message.

[loki.yml · L23–28](../../../infra/loki/loki.yml#L23-L28)

```yaml
limits_config:
  retention_period: 168h
compactor:
  working_directory: /loki/compactor
  retention_enabled: true
  delete_request_store: filesystem
```

Loki has a 168-hour retention period and enables compactor retention. This is a seven-day policy for this store. It does not describe the lifetime of Docker logs, Prometheus samples or audit records.

## What to check

For a missing entry, check its timestamp and service label, then review the filter against the message format using harmless sample text. Compare [the access log filter](structured-logging.md) before assuming Loki lost a request.

---

Previous · [LogQL and label selection](logql.md) · Next · [Request IDs and trace IDs](trace-correlation.md)
