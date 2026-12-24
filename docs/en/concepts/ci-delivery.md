# Temporary environments and delivery scope

**English** · [ภาษาไทย](../../th/concepts/ci-delivery.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Continuous integration

## Does passing CI put the wallet into production?

The E2E workflow builds application images and starts a temporary Compose environment on its runner. It exercises the application through the frontend proxy. The six checked-in workflows contain no step that promotes a release to staging or production.

```mermaid
flowchart TD
    N0["Build local images"] --> N1["Start Compose on runner"] --> N2["Check frontend proxy"] --> N3["Run browser tests"] --> N4["Collect diagnostics"] --> N5["Remove test environment"]
```

## How the wallet implements it

[e2e.yml · L49–61](../../../.github/workflows/e2e.yml#L49-L61)

```yaml
- name: Build images and start the stack
  run: docker compose --profile app up -d --build --wait --wait-timeout 300

- name: Wait for the frontend proxy to reach the API
  run: |
    for _ in $(seq 1 60); do
      code=$(curl -s -o /dev/null -w '%{http_code}' "$PLAYWRIGHT_BASE_URL/api/v1/banks" || true)
      if [ "$code" != "000" ] && [ "$code" != "502" ] && [ "$code" != "503" ]; then
        echo "API reachable (HTTP $code)"; exit 0
      fi
      sleep 2
    done
    echo "API not reachable through the frontend"; exit 1
```

Compose waits for startup. The next step requests the banks endpoint through the frontend and retries connection errors and selected gateway responses. Its condition checks reachability. The browser tests still need to verify actual behavior.

[e2e.yml · L88–94](../../../.github/workflows/e2e.yml#L88-L94)

```yaml
- name: Dump container logs
  if: failure()
  run: docker compose --profile app logs --no-color --tail 300

- name: Stop the stack
  if: always()
  run: docker compose --profile app down -v
```

On failure the job collects recent container output. Cleanup runs regardless of the test result. Its volume-removal flag is for this disposable runner. Do not copy that cleanup command to a development stack containing data you want to keep.

## What to check

The [local verification script](../../../scripts/verify-all.ps1#L16-L17) describes a different volume policy. The repository shows continuous integration and temporary test environments. Any deployment performed by an external platform needs separate evidence.

---

Previous · [CI reports and failure artifacts](ci-artifacts.md) · Next · [Local verification with PowerShell](local-verification.md)
