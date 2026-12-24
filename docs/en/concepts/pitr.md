# Point-in-time recovery

**English** · [ภาษาไทย](../../th/concepts/pitr.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Backup and recovery

## Can we inspect the wallet just before a mistaken change?

Suppose the database contains a first transfer when the base backup is taken. A second transfer commits, then an unwanted third change follows. A recovery target between the last two commits should produce a copy containing two transfers. The live database stays in place.

```mermaid
flowchart TD
    N0["Earlier base backup"] --> N1["Replay archived WAL"] --> N2["Second transfer"] --> N3["Target time"] --> N4["Promote separate copy"] --> N5["Verify ledger"]
    N2 --> N6["Later third change on source"]
```

## How the wallet implements it

[pitr-restore.ps1 · L62–72](../../../scripts/pitr-restore.ps1#L62-L72)

```powershell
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
```

The script chooses a timestamped base before the requested moment, configures WAL replay and writes a recovery signal into a separate data volume. Supply a timestamp with an explicit time zone. Without a target it replays available archived data. The script requests a WAL switch on the source when reachable.

[pitr-restore.ps1 · L94–105](../../../scripts/pitr-restore.ps1#L94-L105)

```powershell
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
```

Once recovery finishes the script reports the latest transfer, counts transfers and checks wallet balances against the ledger. The copy is separate from the running application. Switching customers over would be a further operational decision and could discard legitimate later transfers.

## What to check

See [the tested PowerShell invocation](../concepts.md#recovery-choices). Confirm a known transaction just before the target is present and one just after it is absent. Reconcile the notification database and Kafka separately because the wallet overlay restores neither.

---

Previous · [Physical base backups and retention](base-backups.md) · Next · [Standalone components and bootstrap](angular-bootstrap.md)
