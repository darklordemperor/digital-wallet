<#
.SYNOPSIS
    Shows and changes which of the two PostgreSQL servers of docker-compose.replica.yml is the primary.

.DESCRIPTION
      Status     both servers, and how far the follower is behind
      Failover   the follower becomes the primary. A running primary is stopped first and hands over everything it
                 has, so nothing is lost. If it has crashed, transfers from the last moment may be missing (see Sync).
      Rejoin     the stopped former primary becomes the follower. Payments that only it has are given up.
                 It copies only what differs; -Copy deletes its data and copies everything.
      Sync       a payment is confirmed only when both servers have it. Nothing confirmed can be lost, but without a
                 follower all payments wait.
      Async      a payment is confirmed when the primary has it (the default)

.EXAMPLE
    .\scripts\postgres-replica.ps1
.EXAMPLE
    .\scripts\postgres-replica.ps1 -Action Failover
#>
[CmdletBinding()]
param(
    [ValidateSet('Status', 'Failover', 'Rejoin', 'Sync', 'Async')][string]$Action = 'Status',
    # The same files the stack was started with.
    [string[]]$ComposeFile = @('docker-compose.yml', 'docker-compose.replica.yml'),
    [string]$Project,
    [switch]$Copy
)

$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$compose = @('compose')
if ($Project) { $compose += @('-p', $Project) }
foreach ($file in $ComposeFile) { $compose += @('-f', $file) }
$servers = 'postgres', 'postgres-replica'

# A stopped server is a normal answer here, not an error.
function Invoke-Sql([string]$Server, [string]$Sql) {
    $running = @(docker @compose ps --status running --services)
    if ($running -notcontains $Server) { return $null }
    return docker @compose exec -T $Server psql -U wallet -d wallet -At -v ON_ERROR_STOP=1 -c $Sql
}

function Get-Role([string]$Server) {
    switch (Invoke-Sql $Server 'SELECT pg_is_in_recovery()') { 'f' { 'primary' } 't' { 'follower' } default { 'stopped' } }
}

function Set-SyncMode([string]$Server, [string]$Names) {
    Invoke-Sql $Server "ALTER SYSTEM SET synchronous_standby_names = '$Names'" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Could not change the setting on $Server" }
    Invoke-Sql $Server 'SELECT pg_reload_conf()' | Out-Null
}

$roles = @{}
foreach ($server in $servers) { $roles[$server] = Get-Role $server }
$primary = @($servers | Where-Object { $roles[$_] -eq 'primary' })
$follower = @($servers | Where-Object { $roles[$_] -eq 'follower' })
$stopped = @($servers | Where-Object { $roles[$_] -eq 'stopped' })
if ($primary.Count -gt 1) { throw 'Both servers are primaries. Stop the one that has the older data.' }

switch ($Action) {
    'Status' {
        foreach ($server in $servers) { Write-Host ("{0,-17} {1}" -f $server, $roles[$server]) }
        if ($primary) {
            Invoke-Sql $primary[0] ("SELECT application_name || ': ' || state || ', ' || sync_state || ', ' ||" +
                " pg_wal_lsn_diff(pg_current_wal_lsn(), replay_lsn) || ' bytes behind' FROM pg_stat_replication")
        }
    }
    'Failover' {
        if (-not $follower) { throw 'There is no running follower' }
        $new = $follower[0]
        if ($primary) {
            # Also the fence: from here on the old primary cannot confirm anything. It sends its last log first.
            docker @compose stop $primary[0]
            if ($LASTEXITCODE -ne 0) { throw 'The primary could not be stopped; nothing was changed.' }
        }
        if ((Invoke-Sql $new 'SELECT pg_promote()') -ne 't') { throw "$new was not promoted" }
        # The new primary has no follower yet, so it must not wait for one.
        Set-SyncMode $new ''
        Write-Host "$new is the primary now. Next: -Action Rejoin" -ForegroundColor Green
    }
    'Rejoin' {
        if (-not $primary -or -not $stopped) { throw 'This needs one primary and one stopped server' }
        $old = $stopped[0]
        docker @compose run --rm --no-deps -T -e "REJOIN=$(if ($Copy) { 'copy' } else { 'rewind' })" $old
        if ($LASTEXITCODE -ne 0) {
            throw "$old does not follow yet. If the log it needs is gone, use -Action Rejoin -Copy: that deletes its data first."
        }
        docker @compose up -d --no-deps --wait $old
        if ($LASTEXITCODE -ne 0) { throw "$old did not start" }
        Write-Host "$old follows $($primary[0]) now" -ForegroundColor Green
    }
    default {
        if (-not $primary) { throw 'There is no primary' }
        if ($Action -eq 'Sync' -and -not $follower) { throw 'Without a follower every payment would wait' }
        Set-SyncMode $primary[0] $(if ($Action -eq 'Sync') { '*' } else { '' })
        Write-Host "$($primary[0]): $Action" -ForegroundColor Green
    }
}
