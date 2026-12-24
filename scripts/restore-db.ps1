<#
.SYNOPSIS
    Restores a backup made by backup-db.ps1 into a database and checks it.

.DESCRIPTION
    Verifies the .sha256 file (when present), recreates -TargetDatabase inside the Postgres
    container, runs pg_restore --exit-on-error, then checks the restored data:
      - every wallet balance equals the net of its ledger entries
      - no failed Flyway migration
      - row counts of the money tables
    With -Service notification it checks the migrations and counts the rows of that database.
    The default target is a scratch database (<service>_restore_check) so a drill never touches the
    live data. Restoring over a live database needs -Force and its application stopped.

.EXAMPLE
    .\scripts\restore-db.ps1 -File backups\wallet-20261219T101500Z.dump
.EXAMPLE
    .\scripts\restore-db.ps1 -File backups\wallet-20261219T101500Z.dump -TargetDatabase wallet -Force
.EXAMPLE
    .\scripts\restore-db.ps1 -Service notification -File backups\notification-20261223T101500Z.dump
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$File,
    [ValidateSet('wallet', 'notification')][string]$Service = 'wallet',
    [string]$TargetDatabase = "${Service}_restore_check",
    [string]$Container = $(if ($Service -eq 'wallet') { 'digital-wallet-postgres' } else { 'digital-wallet-notification-postgres' }),
    [string]$User = $Service,
    [switch]$Force,
    # Drop the scratch database after the checks.
    [switch]$DropAfter
)

$ErrorActionPreference = 'Stop'
if (-not (Test-Path $File)) { throw "Backup file not found: $File" }
if ($TargetDatabase -eq $Service -and -not $Force) {
    throw "Refusing to overwrite the live '$Service' database without -Force (stop its application first)."
}

$shaFile = "$File.sha256"
if (Test-Path $shaFile) {
    $expected = ((Get-Content $shaFile -TotalCount 1) -split '\s+')[0]
    $actual = (Get-FileHash -Algorithm SHA256 $File).Hash.ToLowerInvariant()
    if ($expected -ne $actual) { throw "Checksum mismatch for $File (expected $expected, got $actual)" }
    Write-Host 'Checksum OK' -ForegroundColor Green
} else {
    Write-Warning "No $shaFile found; skipping checksum verification."
}

$inContainer = '/tmp/restore-' + [IO.Path]::GetFileName($File)
docker cp $File "${Container}:$inContainer"
if ($LASTEXITCODE -ne 0) { throw 'docker cp failed' }

docker exec $Container dropdb --if-exists --force -U $User $TargetDatabase
if ($LASTEXITCODE -ne 0) { throw 'dropdb failed' }
docker exec $Container createdb -U $User $TargetDatabase
if ($LASTEXITCODE -ne 0) { throw 'createdb failed' }
docker exec $Container pg_restore --no-owner --exit-on-error -U $User -d $TargetDatabase $inContainer
if ($LASTEXITCODE -ne 0) { throw "pg_restore failed (exit $LASTEXITCODE)" }
docker exec $Container rm -f $inContainer | Out-Null

$checkSql = @"
SELECT 'balance_mismatches', count(*) FROM wallets w
 WHERE w.balance <> COALESCE((SELECT SUM(CASE WHEN l.direction = 'CREDIT' THEN l.amount ELSE -l.amount END)
                              FROM ledger_entries l WHERE l.wallet_id = w.id), 0)
UNION ALL SELECT 'failed_migrations', count(*) FROM flyway_schema_history WHERE NOT success
UNION ALL SELECT 'users', count(*) FROM users
UNION ALL SELECT 'wallets', count(*) FROM wallets
UNION ALL SELECT 'ledger_entries', count(*) FROM ledger_entries
UNION ALL SELECT 'transfers', count(*) FROM transfers
UNION ALL SELECT 'topups', count(*) FROM topups;
"@
if ($Service -eq 'notification') {
    $checkSql = @"
SELECT 'failed_migrations', count(*) FROM notification.flyway_schema_history WHERE NOT success
UNION ALL SELECT 'notifications', count(*) FROM notification.notifications
UNION ALL SELECT 'mock_emails', count(*) FROM notification.mock_emails
UNION ALL SELECT 'processed_events', count(*) FROM notification.processed_events;
"@
}
# Tables are in one schema per module since V20; older backups have them all in public.
$searchPath = 'PGOPTIONS=-c search_path=ledger,identity,transfer,payment,public'
$rows = docker exec -e $searchPath $Container psql -U $User -d $TargetDatabase -At -F '=' -c $checkSql
if ($LASTEXITCODE -ne 0) { throw 'verification query failed' }
$rows | ForEach-Object { Write-Host "  $_" }

$failed = $rows | Where-Object { $_ -match '^(balance_mismatches|failed_migrations)=(\d+)$' -and [int]$Matches[2] -gt 0 }
if ($DropAfter -and $TargetDatabase -ne $Service) {
    docker exec $Container dropdb --if-exists -U $User $TargetDatabase | Out-Null
}
if ($failed) {
    Write-Host "Restore check FAILED: $($failed -join ', ')" -ForegroundColor Red
    exit 1
}
Write-Host "Restore into '$TargetDatabase' verified." -ForegroundColor Green
