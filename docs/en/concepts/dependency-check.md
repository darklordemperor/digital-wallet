# OWASP Dependency-Check

**English** · [ภาษาไทย](../../th/concepts/dependency-check.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Security checks

## Why might the deeper Java dependency report be missing from a pull request?

Dependency-Check uses a vulnerability database that can be expensive to refresh. This repository schedules that job weekly and offers manual dispatch. Ordinary pull requests use other dependency checks.

```mermaid
flowchart TD
    N0["Scheduled or manual event"] --> N1["Restore database cache"] --> N2["Analyze Java projects"] --> N3["Apply CVSS threshold"] --> N4["Upload available reports"]
    N5["Ordinary pull request"] --> N6["Other dependency checks"]
```

## How the wallet implements it

[security.yml · L73–77](../../../.github/workflows/security.yml#L73-L77)

```yaml
# Weekly and on demand only: the NVD download is slow and often rate limited (HTTP 429) without NVD_API_KEY.
# Trivy and npm audit above check dependencies on every pull request.
dependency-check:
  if: github.event_name == 'schedule' || github.event_name == 'workflow_dispatch'
  runs-on: ubuntu-latest
```

The job-level condition restricts this part of the Security workflow. The [execution steps](../../../.github/workflows/security.yml#L84-L96) cache data and invoke the security Maven profile for both Java projects with tests and coverage skipped. The regular Java workflows provide test evidence.

[pom.xml · L429–441](../../../backend/pom.xml#L429-L441)

```xml
<groupId>org.owasp</groupId>
<artifactId>dependency-check-maven</artifactId>
<version>13.1.0</version>
<configuration>
	<failBuildOnCVSS>7</failBuildOnCVSS>
	<nvdApiKeyEnvironmentVariable>NVD_API_KEY</nvdApiKeyEnvironmentVariable>
	<suppressionFiles>
		<suppressionFile>${project.basedir}/dependency-check-suppressions.xml</suppressionFile>
	</suppressionFiles>
	<formats>
		<format>HTML</format>
		<format>JSON</format>
	</formats>
```

The backend profile configures a CVSS failure threshold of 7 and HTML and JSON reports. It also references a suppression file. The notification service defines [its own threshold](../../../notification-service/pom.xml#L252). The score is a severity measure, not a test coverage percentage.

## What to check

First confirm the event type and whether each invocation completed. Then inspect [the uploaded reports](../../../.github/workflows/security.yml#L97-L105). A skipped job, an interrupted database update and a completed scan with no blocking matches are three distinct outcomes.

---

Previous · [Trivy repository and image scanning](trivy.md) · Next · [OWASP ZAP baseline and runtime checks](zap-baseline.md)
