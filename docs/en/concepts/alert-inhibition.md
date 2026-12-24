# Alert inhibition and notification routing

**English** · [ภาษาไทย](../../th/concepts/alert-inhibition.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Service levels and alerts

## Why are several alerts firing when the inbox shows only one incident?

One dependency failure can cause several symptoms. Alertmanager uses inhibition rules to suppress selected notifications while their likely cause is active. Prometheus can still show the underlying alerts as firing.

```mermaid
flowchart TD
    N0["Wallet database alert"] --> N1["Suppress matching backend symptoms"]
    N2["Kafka broker alert"] --> N3["Suppress matching publication symptoms"]
    N4["Other firing alerts"] --> N5["Route by severity"] --> N6["Webhook inbox"]
```

## How the wallet implements it

[alertmanager.yml · L21–31](../../../infra/alertmanager/alertmanager.yml#L21-L31)

```yaml
# The cause is enough: no messages about its consequences. They still show in Prometheus and Alertmanager.
inhibit_rules:
  # Without a database everything is slow or fails.
  - source_matchers: ['alertname="PostgreSQLDown"', 'server="wallet"']
    target_matchers: ['alertname=~"WalletBackendDown|HighServerErrorRate|HighP95Latency|HikariPoolExhaustion|LedgerReconciliationStale"']
  - source_matchers: ['alertname="PostgreSQLDown"', 'server="notification"']
    target_matchers: ['alertname="NotificationServiceDown"']
  - source_matchers: ['alertname="KafkaBrokerDown"']
    target_matchers: ['alertname=~"Outbox.+|KafkaConsumer.+"']
  - source_matchers: ['alertname="RedisDown"']
    target_matchers: ['alertname=~"RateLimit.+"']
```

The server label distinguishes the wallet database from the notification database. `KafkaBrokerDown` can inhibit outbox and consumer notifications. `RedisDown` can inhibit rate-limit notifications. These matchers describe expected relationships and do not prove the cause of a particular failure.

[alertmanager.yml · L33–41](../../../infra/alertmanager/alertmanager.yml#L33-L41)

```yaml
receivers:
  - name: inbox
    webhook_configs:
      - url: http://alert-inbox:9099/alerts
        send_resolved: true
  - name: inbox-critical
    webhook_configs:
      - url: http://alert-inbox:9099/alerts?page=true
        send_resolved: true
```

The two receivers use the local alert inbox with different URLs. The critical route adds a page flag. Both accept resolved updates. This repository models a paging path with a webhook inbox. A firing alert alone is no evidence that anyone received a phone call.

## What to check

Compare [group wait and repeat timing](alertmanager.md) with inhibition. A grouped message can be waiting for its delivery time. An inhibited symptom can remain visible without generating its own notification.

---

Previous · [Multi-window burn rate alerts](burn-rate.md) · Next · [Alert runbooks and coverage checks](alert-runbooks.md)
