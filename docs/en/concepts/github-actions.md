# GitHub Actions and path filters

**English** · [ภาษาไทย](../../th/concepts/github-actions.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Continuous integration

## Which checks run when a developer opens a pull request?

The repository splits work across six workflows. A change to a Java class, a browser component or a shared event schema can need different checks. Each workflow independently decides whether the event and changed paths match.

```mermaid
flowchart TD
    N0["Pull request"] --> N1["Evaluate path filters"]
    N1 --> N2["Backend or notification CI"]
    N1 --> N3["Frontend CI"]
    N1 --> N4["Compose E2E"]
    N0 --> N5["Security workflow"]
    N0 --> N6["Conditional Sonar job"]
```

## How the wallet implements it

[backend-ci.yml · L3–17](../../../.github/workflows/backend-ci.yml#L3-L17)

```yaml
on:
  push:
    # Long-lived branches without a pull request are checked too.
    branches: [main, "refactor/**"]
    paths:
      - "backend/**"
      - "docs/openapi.json"
      - "docs/events/**"
      - ".github/workflows/backend-ci.yml"
  pull_request:
    paths:
      - "backend/**"
      - "docs/openapi.json"
      - "docs/events/**"
      - ".github/workflows/backend-ci.yml"
```

Backend CI checks matching pushes to main and refactor branches and matching pull requests. A change under docs/events also triggers [notification CI](../../../.github/workflows/notification-ci.yml#L4-L17), so both sides can exercise the message contract.

[e2e.yml · L9–25](../../../.github/workflows/e2e.yml#L9-L25)

```yaml
    paths:
      - "backend/**"
      - "notification-service/**"
      - "frontend/**"
      - "docker-compose.yml"
      - ".github/workflows/e2e.yml"
  pull_request:
    paths:
      - "backend/**"
      - "notification-service/**"
      - "frontend/**"
      - "docker-compose.yml"
      - ".github/workflows/e2e.yml"

concurrency:
  group: e2e-${{ github.ref }}
  cancel-in-progress: true
```

The E2E path list covers all three application directories, Compose and its own workflow. A newer run for the same ref cancels the older one. Security uses [a separate group per event and ref](../../../.github/workflows/security.yml#L16-L19) so a push does not cancel the weekly check.

## What to check

For a pull request changing only a concept page, these path-filtered app workflows can be absent. [Security](../../../.github/workflows/security.yml#L4-L11) still receives the pull request, and [Sonar](../../../.github/workflows/sonar.yml#L3-L12) has its own conditions. A missing run and a passing run mean different things.

---

Previous · [Angular production build budgets](bundle-budgets.md) · Next · [Build jobs and dependency caches](ci-builds.md)
