<#
.SYNOPSIS
    Copies the inbox and mailbox from the wallet's database into the notification service's own database.

.DESCRIPTION
    Only for a database from before V23. Stop the old notification service, start the new one once (it
    creates its tables), then run this. Rows that are already there are skipped, so it can run again.
    It checks that every old row has a counterpart. With -DropOld it then drops the schema in the wallet's
    database, but only if nothing was written to it since the copy. That cannot be undone: run
    backup-db.ps1 first.

.EXAMPLE
    .\scripts\move-notification-db.ps1
.EXAMPLE
    .\scripts\move-notification-db.ps1 -DropOld
#>
[CmdletBinding()]
param(
    [string]$OldContainer = 'digital-wallet-postgres',
    [string]$NewContainer = 'digital-wallet-notification-postgres',
    [switch]$DropOld
)

$ErrorActionPreference = 'Stop'

function Invoke-Sql([string]$Container, [string]$Name, [string]$Sql) {
    # One transaction per call. SQL goes in as an argument: a pipe from PowerShell 5.1 would change the encoding.
    $out = docker exec $Container psql -X -q -At -v ON_ERROR_STOP=1 -1 -U $Name -d $Name -c $Sql
    if ($LASTEXITCODE -ne 0) { throw "SQL failed in $Container" }
    $out
}

# Per table: the columns, and what makes a row the same row.
$tables = [ordered]@{
    notifications    = @('id, user_id, type, title, body, reference_id, read_at, created_at', @('user_id', 'type', 'reference_id'))
    mock_emails      = @('id, user_id, to_email, subject, body, created_at', @('id'))
    processed_events = @('consumer_group, event_id, processed_at', @('consumer_group', 'event_id'))
}
if ((Invoke-Sql $NewContainer 'notification' "SELECT to_regclass('notification.processed_events') IS NOT NULL") -ne 't') {
    throw 'The new database has no tables yet: start the notification service once, then run this again.'
}

$file = Join-Path ([IO.Path]::GetTempPath()) "move-notification-$PID.csv"
$inside = "/tmp/move-notification-$PID.csv"
$copied = [ordered]@{}
try {
    foreach ($table in $tables.Keys) {
        $columns, $key = $tables[$table]
        if ((Invoke-Sql $OldContainer 'wallet' "SELECT to_regclass('notification.$table') IS NOT NULL") -ne 't') {
            Write-Host "  ${table}: not in the wallet's database"
            continue
        }
        Invoke-Sql $OldContainer 'wallet' "COPY (SELECT $columns FROM notification.$table) TO '$inside' (FORMAT csv)" | Out-Null
        docker cp -q "${OldContainer}:$inside" $file
        if ($LASTEXITCODE -ne 0) { throw 'docker cp from the old database failed' }
        docker cp -q $file "${NewContainer}:$inside"
        if ($LASTEXITCODE -ne 0) { throw 'docker cp to the new database failed' }
        $same = ($key | ForEach-Object { "n.$_ IS NOT DISTINCT FROM o.$_" }) -join ' AND '
        $counts = Invoke-Sql $NewContainer 'notification' @"
CREATE TEMP TABLE o (LIKE notification.$table);
COPY o ($columns) FROM '$inside' (FORMAT csv);
INSERT INTO notification.$table ($columns) SELECT $columns FROM o ON CONFLICT DO NOTHING;
SELECT (SELECT count(*) FROM o) || ' ' ||
       (SELECT count(*) FROM o WHERE NOT EXISTS (SELECT 1 FROM notification.$table n WHERE $same));
"@
        $old, $missing = $counts -split ' '
        if ($missing -ne '0') { throw "$missing of $old rows of $table are not in the new database" }
        $copied[$table] = $old
        Write-Host "  ${table}: $old rows are in the new database"
    }
} finally {
    if (Test-Path $file) { Remove-Item $file }
    docker exec $OldContainer rm -f $inside
    docker exec -u root $NewContainer rm -f $inside
}

if ($copied.Count -eq 0) { Write-Host 'Nothing to move.' -ForegroundColor Green; return }
if (-not $DropOld) {
    Write-Host 'Copied. The old tables are still there; -DropOld removes them.' -ForegroundColor Green
    return
}
$names = ($copied.Keys | ForEach-Object { "notification.$_" }) -join ', '
$changed = ($copied.Keys | ForEach-Object { "(SELECT count(*) FROM notification.$_) <> $($copied[$_])" }) -join ' OR '
Invoke-Sql $OldContainer 'wallet' @"
DO `$`$
BEGIN
    LOCK TABLE $names IN ACCESS EXCLUSIVE MODE;
    IF $changed THEN
        RAISE EXCEPTION 'The old tables changed since the copy. Is the old service still running?';
    END IF;
    DROP TABLE $names;
    DROP TABLE IF EXISTS notification.flyway_schema_history;
    DROP SCHEMA notification;
END
`$`$;
"@ | Out-Null
Write-Host "Copied, and dropped schema notification from the wallet's database." -ForegroundColor Green
