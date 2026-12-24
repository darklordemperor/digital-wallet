<#
.SYNOPSIS
    Takes a consistent logical backup of a database: the wallet (default) or the notification service.

.DESCRIPTION
    Runs pg_dump inside the Postgres container (no local client needed), copies the dump to
    backups\<service>-<UTC timestamp>.dump and writes a .sha256 file next to it. pg_dump reads one
    snapshot, so the dump is consistent while the app keeps running. Restore with restore-db.ps1.

.EXAMPLE
    .\scripts\backup-db.ps1
.EXAMPLE
    .\scripts\backup-db.ps1 -Service notification
.EXAMPLE
    .\scripts\backup-db.ps1 -OutDir D:\wallet-backups
#>
[CmdletBinding()]
param(
    [ValidateSet('wallet', 'notification')][string]$Service = 'wallet',
    [string]$Container = $(if ($Service -eq 'wallet') { 'digital-wallet-postgres' } else { 'digital-wallet-notification-postgres' }),
    [string]$Database = $Service,
    [string]$User = $Service,
    [string]$OutDir = (Join-Path (Split-Path -Parent $PSScriptRoot) 'backups')
)

$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force $OutDir | Out-Null
$stamp = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ')
$name = "$Database-$stamp.dump"
$inContainer = "/tmp/$name"
$target = Join-Path $OutDir $name

docker exec $Container pg_dump -Fc --no-owner -U $User -d $Database -f $inContainer
if ($LASTEXITCODE -ne 0) { throw "pg_dump failed (exit $LASTEXITCODE)" }
docker cp "${Container}:$inContainer" $target
if ($LASTEXITCODE -ne 0) { throw "docker cp failed (exit $LASTEXITCODE)" }
docker exec $Container rm -f $inContainer | Out-Null

$hash = (Get-FileHash -Algorithm SHA256 $target).Hash.ToLowerInvariant()
Set-Content -Encoding ascii -Path "$target.sha256" -Value "$hash  $name"
$sizeKb = [math]::Round((Get-Item $target).Length / 1KB, 1)
Write-Host "Backup written: $target ($sizeKb KB, sha256 $hash)" -ForegroundColor Green
