# SonarQube Cloud and quality gates

**English** · [ภาษาไทย](../../th/concepts/sonarqube.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Quality and coverage

## Does a successful analysis upload mean the quality gate passed?

The workflow prepares source, compiled classes and coverage evidence for SonarQube Cloud. The service evaluates the analysis against its configured conditions. Workflow execution, analysis completion and permission to merge are separate decisions.

```mermaid
flowchart TD
    N0["Eligible event"] --> N1["Check repository variables"]
    N1 --> N2["Missing configuration"] --> N3["Job skipped"]
    N1 --> N4["Configured"] --> N5["Build and collect reports"] --> N6["Submit analysis"] --> N7["Cloud quality gate"]
```

## How the wallet implements it

[sonar.yml · L3–16](../../../.github/workflows/sonar.yml#L3-L16)

```yaml
on:
  push:
    branches: [main]
  pull_request:
    types: [opened, synchronize, reopened]

jobs:
  sonar:
    runs-on: ubuntu-latest
    if: ${{ vars.SONAR_PROJECT_KEY != '' && vars.SONAR_ORGANIZATION != '' }}
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0
```

The workflow listens to pushes to main and the listed pull request events. The job requires project and organization variables. A skipped job provides no evidence about the code’s quality.

[sonar.yml · L40–53](../../../.github/workflows/sonar.yml#L40-L53)

```yaml
- name: Test frontend and generate LCOV report
  working-directory: frontend
  run: |
    npm ci --ignore-scripts
    npm run test:coverage

- name: SonarQube Cloud Scan
  uses: SonarSource/sonarqube-scan-action@v5
  env:
    SONAR_TOKEN: ${{ secrets.SONAR_TOKEN }}
  with:
    args: >
      -Dsonar.projectKey=${{ vars.SONAR_PROJECT_KEY }}
      -Dsonar.organization=${{ vars.SONAR_ORGANIZATION }}
```

After both Java builds, the job generates frontend coverage and invokes the scan action with the repository configuration. The [project properties](../../../sonar-project.properties#L7-L16) identify the source scope and coverage files. The workflow does not explicitly wait for the gate or set its thresholds.

## What to check

For a particular change, compare its revision with the analysis and inspect the individual gate conditions. The workflow files alone cannot tell you the current result or whether repository branch rules require that result.

---

Previous · [PIT mutation testing](mutation-testing.md) · Next · [Angular production build budgets](bundle-budgets.md)
