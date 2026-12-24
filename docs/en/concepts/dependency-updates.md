# Dependabot and npm audit

**English** · [ภาษาไทย](../../th/concepts/dependency-updates.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Security checks

## What happens when a library changes after our code is merged?

The repository schedules version checks for dependencies. Separately, the Security workflow evaluates installed frontend dependencies against known advisories. A proposed version update and a failing vulnerability check call for different review decisions.

```mermaid
flowchart TD
    N0["Weekly Dependabot checks"] --> N1["Proposed updates"] --> N2["Review compatibility"]
    N3["Security workflow"] --> N4["Install locked frontend dependencies"] --> N5["npm audit"] --> N6["Apply severity threshold"]
```

## How the wallet implements it

[dependabot.yml · L1–18](../../../.github/dependabot.yml#L1-L18)

```yaml
version: 2
updates:
  - package-ecosystem: maven
    directory: "/backend"
    schedule:
      interval: weekly
  - package-ecosystem: maven
    directory: "/notification-service"
    schedule:
      interval: weekly
  - package-ecosystem: npm
    directory: "/frontend"
    schedule:
      interval: weekly
  - package-ecosystem: github-actions
    directory: "/"
    schedule:
      interval: weekly
```

The config covers Maven in each Java project, npm in the frontend and GitHub Actions at the root. Each ecosystem has a weekly update schedule. That schedule does not establish whether a proposed update is compatible.

[security.yml · L60–64](../../../.github/workflows/security.yml#L60-L64)

```yaml
- name: npm audit (high+)
  working-directory: frontend
  run: |
    npm ci --no-fund --ignore-scripts
    npm audit --audit-level=high
```

The frontend job installs from the lockfile and sets high as the npm audit failure threshold. Lower-severity findings can still appear in output. The workflow also runs on [a weekly schedule](../../../.github/workflows/security.yml#L4-L11) because advisories can change between commits.

## What to check

When reviewing an update, identify which application imports the dependency and read that application’s tests. The Maven projects have a separate [Dependency-Check job](dependency-check.md).

---

Previous · [Testing workflows and alert rules](monitoring-tests.md) · Next · [Trivy repository and image scanning](trivy.md)
