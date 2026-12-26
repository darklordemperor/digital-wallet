# Alert runbooks and coverage checks

**English** · [ภาษาไทย](../../th/concepts/alert-runbooks.md) · [Languages](../../../README.md)

[README](../../../README.en.md#observability) · [Guide](../concepts.md#finding-a-delay) · Service levels and alerts

## How does a warning lead to a useful investigation?

An alert should give the responder a next step. The project pairs alert names with sections in a runbook and checks the two lists in CI. For example, a high HTTP percentile leads to checks on database waits and connection pressure.

```mermaid
flowchart TD
    N0["Prometheus alert names"] --> N1["Compare sets"]
    N2["Runbook headings"] --> N1
    N1 --> N3["Missing or obsolete heading"] --> N4["Fail check"]
    N1 --> N5["Same nonempty set"] --> N6["Coverage passes"]
```

## How the wallet implements it

[alerts.yml · L178–184](../../../infra/prometheus/alerts.yml#L178-L184)

```yaml
- alert: HighP95Latency
  expr: histogram_quantile(0.95, sum by (le) (rate(http_server_requests_seconds_bucket[5m]))) > 1
  for: 10m
  labels:
    severity: warning
  annotations:
    summary: "p95 HTTP latency above 1s"
```

The alert has a stable name, threshold and severity. The matching [HighP95Latency section](../../observability/runbook.md#highp95latency) directs the responder to compare lock waits, connection pool activity and long transactions. A slowdown alone cannot identify which one is responsible.

[check-runbook.mjs · L9–23](../../../scripts/check-runbook.mjs#L9-L23)

```javascript
const ruleFiles = globSync('infra/prometheus/*/*.rules.yml', { cwd: fileURLToPath(root) }).map((path) =>
  path.replaceAll('\\', '/'),
);
const rules = all(
  ['infra/prometheus/alerts.yml', ...ruleFiles].map(read).join('\n'),
  /^\s*- alert: (\w+)/gm,
);
const sections = all(read('docs/observability/runbook.md'), /^### (\w+)/gm);
const missing = [...rules].filter((name) => !sections.has(name));
const stale = [...sections].filter((name) => !rules.has(name));

if (rules.size === 0 || missing.length || stale.length) {
  console.error('Alerts without a section:', missing, 'sections without an alert:', stale);
  process.exit(1);
}
```

The script reads the main alert file and rule files in subdirectories. It extracts alert names and third-level runbook headings, then fails for an empty alert set, a missing section or an obsolete section. It checks names, leaving the quality of the instructions for review.

## What to check

Run `node scripts/check-runbook.mjs` from the project root. Then compare one section with the corresponding query and [rule tests](monitoring-tests.md). A matching heading alone cannot verify thresholds or delivery.

---

Previous · [Alert inhibition and notification routing](alert-inhibition.md) · Next · [Event-driven architecture](event-driven-architecture.md)
