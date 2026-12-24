# Trivy repository and image scanning

**English** · [ภาษาไทย](../../th/concepts/trivy.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Security checks

## Why check the source tree and the built images separately?

A package manifest describes application dependencies. An image also contains software from the base image and build process. The Security workflow covers these two inputs in separate jobs, so a clean repository result can coexist with an image finding.

```mermaid
flowchart TD
    N0["Repository checkout"] --> N1["Dependency and secret checks"] --> N2["Repository result"]
    N3["Compose builds"] --> N4["Backend image"] --> N5["Image results"]
    N3 --> N6["Notification image"] --> N5
    N3 --> N7["Frontend image"] --> N5
```

## How the wallet implements it

[security.yml · L65–71](../../../.github/workflows/security.yml#L65-L71)

```yaml
- name: Trivy repo scan (dependencies + secrets)
  if: ${{ !cancelled() }}
  run: >
    docker run --rm -v "$PWD:/src:ro" aquasec/trivy:0.77.0 fs --offline-scan
    --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 --no-progress
    --ignorefile /src/.trivyignore --scanners vuln,secret
    --skip-dirs /src/frontend/node_modules,/src/backend/target,/src/notification-service/target /src
```

The filesystem job enables vulnerability and secret checks. It excludes generated dependency and target directories and reads [the repository ignore file](../../../.trivyignore). Its condition allows the step to run after a preceding audit failure unless the run was cancelled.

[security.yml · L124–130](../../../.github/workflows/security.yml#L124-L130)

```yaml
- name: Trivy image scan
  run: |
    for image in digital-wallet-backend:latest digital-wallet-notification:latest digital-wallet-frontend:latest; do
      docker run --rm -v /var/run/docker.sock:/var/run/docker.sock -v "$PWD:/src:ro" aquasec/trivy:0.77.0 image \
        --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 --no-progress \
        --ignorefile /src/.trivyignore "$image"
    done
```

The image step iterates over the three built application images. The configured vulnerability filters select high and critical severity and ignore unfixed vulnerabilities. A qualifying finding yields a failing exit code. The loop can stop at the first failed invocation.

## What to check

Read the job log to establish which image names were actually processed. A passing result applies to the configured scope and filters. It does not establish that every dependency is free of known issues.

---

Previous · [Dependabot and npm audit](dependency-updates.md) · Next · [OWASP Dependency-Check](dependency-check.md)
