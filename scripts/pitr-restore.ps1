<#
.SYNOPSIS
    Restores the wallet database as it was at a moment in the past, into a new container next to the live one.

.DESCRIPTION
    Takes the newest base backup before -At and replays the archived log up to that moment. The live database is only
    read. Then it checks the result: every balance equals its ledger entries. Without -At it restores everything in the
    archive.

    What to do with the result is a decision for people: copy single rows back (a deleted alias), or stop the
    application and let it use the restored database. Going back as a whole loses everything after that moment,
    also correct transfers.

.EXAMPLE
    .\scripts\pitr-restore.ps1 -At '2026-12-23 10:29:59+07'
.EXAMPLE
    docker exec -it wallet-pitr-restore psql -U wallet -d wallet
.EXAMPLE
    .\scripts\pitr-restore.ps1 -Remove
#>
[CmdletBinding()]
param(
    # With a time zone. The moment just before the mistake.
    [string]$At,
    [string]$Container = 'digital-wallet-postgres',
    [string]$Target = 'wallet-pitr-restore',
    [string]$User = 'wallet',
    [string]$Database = 'wallet',
    # Deletes the restored copy (container and volume).
    [switch]$Remove
)

$ErrorActionPreference = 'Stop'
$volume = "$Target-data"
$owned = docker ps -a --filter "name=^$Target`$" --filter 'label=digital-wallet.pitr=restore' --format '{{.Names}}'
if ($Remove) {
    if (-not $owned) { throw "No restored copy named $Target" }
    docker rm -f $Target | Out-Null
    docker volume rm $volume | Out-Null
    Write-Host "Removed $Target"
    return
}
if ($owned) { throw "$Target exists. Remove it first: .\scripts\pitr-restore.ps1 -Remove" }

$moment = $null
if ($At) {
    if ($At -notmatch '(Z|[+-]\d{2}(:?\d{2})?)$') { throw "Give -At with a time zone, for example '2026-12-23 10:29:59+07'" }
    $moment = [DateTimeOffset]::Parse($At, [Globalization.CultureInfo]::InvariantCulture).ToUniversalTime()
    if ($moment -gt [DateTimeOffset]::UtcNow) { throw "$At is in the future" }
}
$watch = [Diagnostics.Stopwatch]::StartNew()

# The latest changes are in a file that is not full yet; close it so that it is archived.
docker exec $Container psql -U $User -d postgres -Atqc 'SELECT pg_switch_wal()' | Out-Null
if ($LASTEXITCODE -ne 0) { Write-Warning 'The live server does not answer: only what is already archived can be restored.' }
$image = docker inspect -f '{{.Config.Image}}' $Container
# As JSON: quotation marks inside an argument reach docker differently from PowerShell 5 and 7.
$mounts = docker inspect -f '{{json .Mounts}}' $Container | ConvertFrom-Json
$archive = ($mounts | Where-Object { $_.Destination -eq '/archive' }).Name
if (-not $archive) { throw "$Container has no /archive. Was the stack started with docker-compose.pitr.yml?" }

$backups = @(docker run --rm -v "${archive}:/archive:ro" $image ls /archive/base | Where-Object { $_ -match '^\d{8}T\d{6}Z$' } | Sort-Object -Descending)
$stamp = if ($moment) { $moment.ToString('yyyyMMddTHHmmssZ') } else { '99991231T235959Z' }
# The name is the time the backup began. If it had not ended before -At, PostgreSQL refuses below.
$base = $backups | Where-Object { [string]::CompareOrdinal($_, $stamp) -lt 0 } | Select-Object -First 1
if (-not $base) { throw "No base backup before $At. Existing: $($backups -join ', ')" }

$settings = "restore_command = 'cp /archive/wal/%f %p'`nrecovery_target_action = 'promote'`narchive_mode = off`n"
if ($moment) { $settings += "recovery_target_time = '$($moment.ToString('yyyy-MM-dd HH:mm:ss.ffffff'))+00'`n" }
$encoded = [Convert]::ToBase64String([Text.Encoding]::ASCII.GetBytes($settings))
$unpack = 'set -e; umask 077; d=/var/lib/postgresql/18/docker; mkdir -p $d; tar -xzf /archive/base/$BASE/base.tar.gz -C $d;' +
    ' echo $SETTINGS | base64 -d >> $d/postgresql.auto.conf; touch $d/recovery.signal; chown -R postgres:postgres /var/lib/postgresql'
Write-Host "Restoring base backup $base, then replaying the log" -ForegroundColor Cyan
docker volume create --label digital-wallet.pitr=restore $volume | Out-Null
docker run --rm -v "${archive}:/archive:ro" -v "${volume}:/var/lib/postgresql" -e "BASE=$base" -e "SETTINGS=$encoded" $image sh -c $unpack
if ($LASTEXITCODE -ne 0) { throw 'The base backup could not be unpacked' }
# No published port: look into it with docker exec.
docker run -d --name $Target --label digital-wallet.pitr=restore -v "${archive}:/archive:ro" -v "${volume}:/var/lib/postgresql" $image | Out-Null
if ($LASTEXITCODE -ne 0) { throw "The container $Target could not be started" }

$ready = $false
foreach ($attempt in 1..600) {
    Start-Sleep -Seconds 1
    if ((docker inspect -f '{{.State.Running}}' $Target) -ne 'true') { break }
    # Quiet until the server accepts connections. "f" means that the replay is over.
    $state = docker exec $Target sh -c "psql -U $User -d $Database -Atc 'SELECT pg_is_in_recovery()' 2>/dev/null || true"
    if ($state -eq 'f') { $ready = $true; break }
}
if (-not $ready) {
    docker logs --tail 15 $Target
    throw "The replay did not reach that moment. Clean up with .\scripts\pitr-restore.ps1 -Remove"
}

$check = @"
SELECT 'last_transfer', coalesce(max(created_at)::text, 'none') FROM transfer.transfers
UNION ALL SELECT 'transfers', count(*)::text FROM transfer.transfers
UNION ALL SELECT 'balance_mismatches', count(*)::text FROM ledger.wallets w
 WHERE w.balance <> coalesce((SELECT sum(CASE WHEN l.direction = 'CREDIT' THEN l.amount ELSE -l.amount END)
                              FROM ledger.ledger_entries l WHERE l.wallet_id = w.id), 0);
"@
$rows = docker exec $Target psql -U $User -d $Database -At -F '=' -c $check
if ($LASTEXITCODE -ne 0) { throw 'The check could not be run' }
$rows | ForEach-Object { Write-Host "  $_" }
if ($rows -notcontains 'balance_mismatches=0') { throw 'Balances do not match the ledger in the restored copy' }
Write-Host ("Restored into {0} in {1:n0} s. Look into it: docker exec -it {0} psql -U {2} -d {3}" -f $Target, $watch.Elapsed.TotalSeconds, $User, $Database) -ForegroundColor Green
