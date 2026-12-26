# Testing workflows and alert rules

**English** · [ภาษาไทย](../../th/concepts/monitoring-tests.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Continuous integration

## How do we check that an operations alert will fire at the intended time?

The Security workflow also checks operational configuration. Its separate jobs validate workflow definitions, monitoring rules, alert routing and runbook coverage. A valid configuration can still encode the wrong timing, so the project supplies simulated metric histories.

```mermaid
flowchart TD
    N0["Workflow files"] --> N1["actionlint"]
    N2["Prometheus settings"] --> N3["Validate config"] --> N4["Simulated metric samples"] --> N5["Expected alerts"]
    N6["Alertmanager settings"] --> N7["Check receivers"]
    N8["Alert names"] --> N9["Runbook coverage"]
```

## How the wallet implements it

[security.yml · L33–48](../../../.github/workflows/security.yml#L33-L48)

```yaml
- name: Alert rules
  run: |
    promtool() { docker run --rm -v "$PWD/infra/prometheus:/etc/prometheus:ro" --entrypoint promtool prom/prometheus:v3.2.1 "$@"; }
    promtool check config /etc/prometheus/prometheus.yml
    for file in infra/prometheus/*/*.test.yml; do promtool test rules "/etc/${file#infra/}"; done
- name: Alert routing
  run: |
    amtool() { docker run --rm -v "$PWD/infra/alertmanager:/etc/alertmanager:ro" --entrypoint amtool prom/alertmanager:v0.28.1 "$@"; }
    config=/etc/alertmanager/alertmanager.yml
    amtool check-config "$config"
    amtool config routes test --config.file="$config" --verify.receivers=inbox-critical severity=critical
    amtool config routes test --config.file="$config" --verify.receivers=inbox severity=warning
- name: Kubernetes manifests
  run: helm lint --strict infra/helm/wallet && helm template infra/helm/wallet > /dev/null
- name: Runbook covers every alert
  run: node scripts/check-runbook.mjs
```

Promtool checks the configuration and runs each rule fixture in the subdirectories. Amtool checks the Alertmanager configuration and verifies the critical and warning routes. The final script checks that alert names have corresponding runbook sections.

[dependencies.test.yml · L33–41](../../../infra/prometheus/monitoring/dependencies.test.yml#L33-L41)

```yaml
alert_rule_test:
  - eval_time: 15s
    alertname: PostgreSQLArchivingFailed
    exp_alerts: []
  - eval_time: 1m
    alertname: PostgreSQLArchivingFailed
    exp_alerts:
      - exp_labels: {severity: critical, server: wallet}
        exp_annotations: {summary: "PostgreSQL cannot archive its log: wallet"}
```

The fixture expects no archiving alert at 15 seconds and a critical alert at one minute for the supplied series. A changed delay, label or summary can break the expected result without any YAML syntax error.

## What to check

Run `node scripts/check-runbook.mjs` from the repository root for documentation coverage. [Actionlint](../../../.github/workflows/security.yml#L22-L27) checks workflow definitions separately. These checks do not send a live alert.

---

Previous · [Local verification with PowerShell](local-verification.md) · Next · [Dependabot and npm audit](dependency-updates.md)
