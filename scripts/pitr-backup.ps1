<#
.SYNOPSIS
    Takes a base backup for point-in-time recovery and removes old ones.

.DESCRIPTION
    Needs the stack to run with docker-compose.pitr.yml. The application keeps running. Keeps the newest -Keep base
    backups and the log files that they need. The oldest one kept is the earliest moment you can return to.

.EXAMPLE
    .\scripts\pitr-backup.ps1
.EXAMPLE
    .\scripts\pitr-backup.ps1 -Keep 7
#>
[CmdletBinding()]
param(
    [string]$Container = 'digital-wallet-postgres',
    [string]$User = 'wallet',
    [ValidateRange(1, 1000)][int]$Keep = 3
)

$ErrorActionPreference = 'Stop'
$mode = docker exec $Container psql -U $User -d postgres -Atc 'SHOW archive_mode'
if ($LASTEXITCODE -ne 0) { throw "$Container is not running" }
if ($mode -ne 'on') { throw 'Archiving is off. Start the stack with -f docker-compose.yml -f docker-compose.pitr.yml.' }

$name = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ')
# Written under another name first: a directory with a plain time stamp is always complete.
docker exec --user postgres $Container pg_basebackup -U $User -D "/archive/base/$name.partial" -Ft -z -X none --checkpoint=fast
if ($LASTEXITCODE -ne 0) {
    docker exec $Container rm -rf "/archive/base/$name.partial"
    throw 'pg_basebackup failed'
}
docker exec $Container mv "/archive/base/$name.partial" "/archive/base/$name"
if ($LASTEXITCODE -ne 0) { throw 'The backup could not be renamed' }

$backups = @(docker exec $Container ls /archive/base | Where-Object { $_ -match '^\d{8}T\d{6}Z$' } | Sort-Object -Descending)
foreach ($old in ($backups | Select-Object -Skip $Keep)) {
    docker exec $Container rm -rf "/archive/base/$old"
    Write-Host "Removed the old base backup $old"
}
$oldest = $backups | Select-Object -First $Keep | Select-Object -Last 1
# The backup's label names the first log file it needs. Everything before that is of no use any more.
$label = docker exec $Container tar -xzOf "/archive/base/$oldest/base.tar.gz" backup_label
$first = [regex]::Match(($label -join "`n"), 'START WAL LOCATION: \S+ \(file ([0-9A-F]{24})\)').Groups[1].Value
if (-not $first) { throw "No start position in the backup $oldest; no log files were removed." }
docker exec --user postgres $Container pg_archivecleanup /archive/wal $first
if ($LASTEXITCODE -ne 0) { throw 'pg_archivecleanup failed' }

$size = docker exec $Container du -sh /archive
Write-Host "Base backup $name written. Earliest moment to return to: $oldest. Archive: $(($size -split '\s+')[0])" -ForegroundColor Green
