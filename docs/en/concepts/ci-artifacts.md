# CI reports and failure artifacts

**English** · [ภาษาไทย](../../th/concepts/ci-artifacts.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Continuous integration

## What can a developer inspect after a runner disappears?

Reports created on a temporary runner disappear with its working directory unless a workflow preserves them. The wallet uploads different reports under different conditions. The artifact name helps locate the evidence for a particular run.

```mermaid
flowchart TD
    N0["Backend PIT step"] --> N1["Always attempt PIT upload"]
    N2["Browser failure"] --> N3["Upload Playwright report"]
    N4["Security reports"] --> N5["Attempt report upload"]
    N1 --> N6["Workflow artifacts"]
    N3 --> N6
    N5 --> N6
```

## How the wallet implements it

[backend-ci.yml · L45–52](../../../.github/workflows/backend-ci.yml#L45-L52)

```yaml
- name: Upload PIT report
  if: always()
  uses: actions/upload-artifact@v4
  with:
    name: pit-report
    path: backend/target/pit-reports
    retention-days: 7
    if-no-files-found: ignore
```

The mutation report upload is attempted even after a failure. An absent directory is ignored, so an upload step alone cannot prove that PIT reached the report-writing stage.

[e2e.yml · L80–86](../../../.github/workflows/e2e.yml#L80-L86)

```yaml
- name: Upload Playwright report
  if: failure()
  uses: actions/upload-artifact@v4
  with:
    name: playwright-report
    path: frontend/playwright-report
    retention-days: 7
```

The browser report is uploaded on failure. Both examples request seven days of retention. The [browser configuration](../../../frontend/playwright.config.ts#L6-L12) also records a trace on the first retry. An early stack startup failure may occur before any browser report exists.

## What to check

Look for pit-report or playwright-report on the matching run. For security jobs, check [Dependency-Check report paths](../../../.github/workflows/security.yml#L97-L105) and [ZAP report paths](../../../.github/workflows/security.yml#L139-L145). An artifact is diagnostic output, not a deployed release.

---

Previous · [Build jobs and dependency caches](ci-builds.md) · Next · [Temporary environments and delivery scope](ci-delivery.md)
