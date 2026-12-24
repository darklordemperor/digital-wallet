<#
.SYNOPSIS
    Replaces all instances of the backend or the notification service without an outage.

.DESCRIPTION
    1. Builds the image (-Build) and starts as many new instances as there are old ones, next to them.
    2. Waits until the new ones are healthy. If they are not, removes them again; the old ones never stopped.
    3. Stops the old ones, one at a time. Each takes no new requests, finishes the current ones and ends.
    New instances also read .env again, so this is how a changed setting or key takes effect.

    For a moment both versions run on the same database. A migration must therefore work with the previous version
    too: first add (new column, new table), use it, and remove the old one in a later release.

.EXAMPLE
    .\scripts\rolling-update.ps1 -Build
.EXAMPLE
    .\scripts\rolling-update.ps1 -Service notification
.EXAMPLE
    .\scripts\rolling-update.ps1 -ComposeFile docker-compose.yml, docker-compose.kafka-cluster.yml
#>
[CmdletBinding()]
param(
    [ValidateSet('backend', 'notification')][string]$Service = 'backend',
    [switch]$Build,
    # The same files the stack was started with.
    [string[]]$ComposeFile = @('docker-compose.yml'),
    [string]$Project,
    [int]$HealthTimeoutSeconds = 180
)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$compose = @('compose')
if ($Project) { $compose += @('-p', $Project) }
foreach ($file in $ComposeFile) { $compose += @('-f', $file) }
$compose += @('--profile', 'app')

function Get-Instance {
    $ids = @(docker @compose ps -q $Service)
    if ($LASTEXITCODE -ne 0) { throw 'docker compose ps failed' }
    return $ids
}

$old = @(Get-Instance)
if ($old.Count -eq 0) { throw "No running $Service. Start the stack first: docker compose --profile app up -d --build" }
if ($Build) {
    docker @compose build $Service
    if ($LASTEXITCODE -ne 0) { throw 'The build failed; nothing was changed.' }
}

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
if (-not $healthy) {
    foreach ($id in $new) {
        docker logs --tail 5 $id
        docker rm -f $id | Out-Null
    }
    throw "The new $Service did not become healthy and was removed. The old instances are still running."
}

# nginx asks for the addresses every 5 seconds; let it learn the new ones first.
Start-Sleep -Seconds 7
foreach ($id in $old) {
    Write-Host "Stopping $($id.Substring(0, 12))"
    docker stop --time 40 $id | Out-Null
    docker rm $id | Out-Null
    Start-Sleep -Seconds 6
}
Write-Host "$Service replaced: $($new.Count) instance(s) running." -ForegroundColor Green
