# Rolling updates and graceful shutdown

**English** · [ภาษาไทย](../../th/concepts/rolling-updates.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Docker and runtime operations

## How does a new version take over while customers are still connected?

The local update script starts an additional set of application instances beside the existing ones. It waits for the new set to become healthy before it retires the old instances. Both versions briefly share the same services and database.

```mermaid
flowchart TD
    N0["Old instances serving"] --> N1["Start additional instances"] --> N2["Check new health"]
    N2 --> N3["Unhealthy"] --> N4["Keep old instances"]
    N2 --> N5["Healthy"] --> N6["Wait for DNS refresh"] --> N7["Stop old instances in sequence"]
```

## How the wallet implements it

[rolling-update.ps1 · L51–63](../../../scripts/rolling-update.ps1#L51-L63)

```powershell
Write-Host "Starting $($old.Count) new next to $($old.Count) old $Service instance(s)" -ForegroundColor Cyan
docker @compose up -d --no-deps --no-build --no-recreate --scale "$Service=$($old.Count * 2)" $Service
$started = $LASTEXITCODE -eq 0
$new = @(Get-Instance | Where-Object { $_ -notin $old })

$deadline = (Get-Date).AddSeconds($HealthTimeoutSeconds)
$healthy = $false
while ($started -and -not $healthy -and (Get-Date) -lt $deadline) {
    Start-Sleep -Seconds 2
    $states = @($new | ForEach-Object { docker inspect -f '{{.State.Status}} {{.State.Health.Status}}' $_ })
    if ($states -match '^exited|unhealthy') { break }
    $healthy = $new.Count -eq $old.Count -and @($states -eq 'running healthy').Count -eq $new.Count
}
```

The script doubles the current instance count without recreating existing containers. It identifies the new IDs and polls their Docker health. A failure before the handoff leaves the old instances running and triggers [cleanup of the new set](../../../scripts/rolling-update.ps1#L64-L70).

[rolling-update.ps1 · L72–79](../../../scripts/rolling-update.ps1#L72-L79)

```powershell
# nginx asks for the addresses every 5 seconds; let it learn the new ones first.
Start-Sleep -Seconds 7
foreach ($id in $old) {
    Write-Host "Stopping $($id.Substring(0, 12))"
    docker stop --time 40 $id | Out-Null
    docker rm $id | Out-Null
    Start-Sleep -Seconds 6
}
```

The script allows time for nginx to discover the new addresses. It stops the old instances one at a time with a forty-second stop timeout. The temporary overlap also increases potential database connection demand.

## What to check

Review [migration compatibility](migration-compatibility.md) and [connection pooling](connection-pooling.md) before interpreting the health check as proof of compatibility. This script is a local operations tool, separate from the GitHub Actions workflows.

---

Previous · [Startup, readiness and liveness](health-checks.md) · Next · [nginx reverse proxy](nginx-proxy.md)
