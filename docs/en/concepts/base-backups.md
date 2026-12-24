# Physical base backups and retention

**English** · [ภาษาไทย](../../th/concepts/base-backups.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Backup and recovery

## Why can an older base backup still need many log files?

A base backup is a copy of the PostgreSQL cluster files used to start replay. The script relies on archived WAL for the rest. Retaining three copies is useful only if each has the required logs. The default count is three backups, with no fixed number of days implied.

```mermaid
flowchart TD
    N0["Check archive mode"] --> N1["Create compressed base copy"] --> N2["Publish completed directory"] --> N3["Identify oldest retained base"] --> N4["Read first required WAL"] --> N5["Clean up earlier logs"]
```

## How the wallet implements it

[pitr-backup.ps1 · L21–28](../../../scripts/pitr-backup.ps1#L21-L28)

```powershell
$ErrorActionPreference = 'Stop'
$mode = docker exec $Container psql -U $User -d postgres -Atc 'SHOW archive_mode'
if ($LASTEXITCODE -ne 0) { throw "$Container is not running" }
if ($mode -ne 'on') { throw 'Archiving is off. Start the stack with -f docker-compose.yml -f docker-compose.pitr.yml.' }

$name = (Get-Date).ToUniversalTime().ToString('yyyyMMddTHHmmssZ')
# Written under another name first: a directory with a plain time stamp is always complete.
docker exec --user postgres $Container pg_basebackup -U $User -D "/archive/base/$name.partial" -Ft -z -X none --checkpoint=fast
```

The script checks archive mode before starting. It creates a compressed tar backup with WAL supplied separately. A temporary directory name distinguishes an in-progress copy from completed candidates. The [retention option](../../../scripts/pitr-backup.ps1#L15-L19) controls how many completed copies to keep.

[pitr-backup.ps1 · L41–47](../../../scripts/pitr-backup.ps1#L41-L47)

```powershell
$oldest = $backups | Select-Object -First $Keep | Select-Object -Last 1
# The backup's label names the first log file it needs. Everything before that is of no use any more.
$label = docker exec $Container tar -xzOf "/archive/base/$oldest/base.tar.gz" backup_label
$first = [regex]::Match(($label -join "`n"), 'START WAL LOCATION: \S+ \(file ([0-9A-F]{24})\)').Groups[1].Value
if (-not $first) { throw "No start position in the backup $oldest; no log files were removed." }
docker exec --user postgres $Container pg_archivecleanup /archive/wal $first
if ($LASTEXITCODE -ne 0) { throw 'pg_archivecleanup failed' }
```

The backup label records the first WAL segment needed by the oldest retained base. The cleanup step uses that boundary. If the script cannot determine the segment, it stops before pruning the archived WAL.

## What to check

Inspect both backup times and log continuity before promising a recovery window. The script also [removes older base copies](../../../scripts/pitr-backup.ps1#L33-L40). A logical .dump file cannot substitute for the physical base in this workflow.

---

Previous · [Write-ahead logs and archiving](wal-archiving.md) · Next · [Point-in-time recovery](pitr.md)
