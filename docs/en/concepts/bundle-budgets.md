# Angular production build budgets

**English** · [ภาษาไทย](../../th/concepts/bundle-budgets.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Quality and coverage

## Can a new feature make the app too heavy even if it works?

The production build has explicit size limits. A warning flags growth for review. Crossing an error limit fails the build. This gives reviewers a signal when a change makes the initial download or a component stylesheet larger.

```mermaid
flowchart TD
    N0["Production build"] --> N1["Measure output"]
    N1 --> N2["Initial bundle"] --> N3["Compare initial budget"]
    N1 --> N4["Component style"] --> N5["Compare style budget"]
    N3 --> N6["Warn or fail"]
    N5 --> N6
```

## How the wallet implements it

[angular.json · L45–56](../../../frontend/angular.json#L45-L56)

```json
"budgets": [
  {
    "type": "initial",
    "maximumWarning": "500kB",
    "maximumError": "1MB"
  },
  {
    "type": "anyComponentStyle",
    "maximumWarning": "4kB",
    "maximumError": "8kB"
  }
],
```

The initial output has a 500 kB warning and a 1 MB error budget. Individual component styles have 4 kB and 8 kB limits. The two categories point to different places to investigate.

[frontend-ci.yml · L41–48](../../../.github/workflows/frontend-ci.yml#L41-L48)

```yaml
- name: API contract (generated types up to date + models compatible)
  run: npm run api:check

- name: Run unit tests
  run: npm test -- --watch=false

- name: Build production bundle
  run: npm run build
```

Frontend CI builds after API compatibility and unit tests. Passing those earlier checks does not establish that the production output meets the configured budgets.

## What to check

Run `npm run build` in `frontend/`. Inspect which budget generated the message before changing imports or styles. A bundle-size budget does not measure how long Angular spends rendering a transaction list.

---

Previous · [SonarQube Cloud and quality gates](sonarqube.md) · Next · [GitHub Actions and path filters](github-actions.md)
