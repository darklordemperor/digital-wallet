# Alert rules and Alertmanager

**English** · [ภาษาไทย](../../th/concepts/alertmanager.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Related · [Alert inhibition and notification routing](alert-inhibition.md)

## Why did a warning arrive later than the first slow payment?

A single slow payment need not trigger a notification. Prometheus evaluates a condition over time. Alertmanager groups firing alerts and determines when to notify the configured receiver.

```mermaid
flowchart TD
    N0["Oldest pending exceeds 60 seconds"] --> N1["Condition persists for two minutes"] --> N2["Prometheus fires"] --> N3["Alertmanager groups warnings"] --> N4["Inbox"]
```

## How the wallet implements it

[alerts.yml · L57–63](../../../infra/prometheus/alerts.yml#L57-L63)

```yaml
- alert: OutboxPublisherLagging
  expr: wallet_outbox_oldest_pending_age_seconds > 60
  for: 2m
  labels:
    severity: warning
  annotations:
    summary: "Outbox publisher lag {{ $value | humanizeDuration }}"
```

This rule requires the age to stay above 60 seconds for two minutes. If the backlog clears during that window, the condition resets. The rule is about the oldest unpublished event, not the duration of one HTTP response.

[alertmanager.yml · L3–19](../../../infra/alertmanager/alertmanager.yml#L3-L19)

```yaml
route:
  receiver: inbox
  # One message for all alerts of the same name, for example the lag of three consumer groups.
  group_by: [alertname]
  # Nobody has to get up for a warning, so it waits. The critical alerts behind it (such as RedisDown) need a minute to
  # fire, and the rules below can only hold back a message that has not been sent yet.
  group_wait: 2m
  # Something joined or left the group.
  group_interval: 5m
  # Still firing and nothing changed.
  repeat_interval: 12h
  routes:
    - matchers: ['severity="critical"']
      receiver: inbox-critical
      group_wait: 10s
      group_interval: 1m
      repeat_interval: 1h
```

The default route groups by alert name and waits two minutes for a new group. Critical alerts use a shorter route. Evaluation intervals, grouping and existing alerts all affect delivery time.

## What to check

Use [OutboxPublisherLagging](../../observability/runbook.md#outboxpublisherlagging) to investigate Kafka and publisher errors. Check whether the rule is pending or firing before diagnosing the notification route.

---

Previous · [Grafana dashboards and Explore](grafana.md) · Next · [Password hashing with BCrypt](passwords.md) · [Monitoring runbook](../../observability/runbook.md)
