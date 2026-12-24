# Scratch restores and consistency checks

**English** · [ภาษาไทย](../../th/concepts/restore-validation.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Backup and recovery

## How do we tell whether a dump is usable?

Restoring a copy lets an operator inspect the recovered data before considering any live change. The script recreates the chosen target database. Its default scratch names are wallet_restore_check and notification_restore_check. Existing contents of that target are replaced.

```mermaid
flowchart TD
    N0["Dump file"] --> N1["Check sidecar when present"] --> N2["Recreate scratch database"] --> N3["Restore contents"]
    N3 --> N4["Check migration history"]
    N3 --> N5["Check wallet balances against ledger"]
    N3 --> N6["Inspect row counts"]
```

## How the wallet implements it

[restore-db.ps1 · L40–48](../../../scripts/restore-db.ps1#L40-L48)

```powershell
$shaFile = "$File.sha256"
if (Test-Path $shaFile) {
    $expected = ((Get-Content $shaFile -TotalCount 1) -split '\s+')[0]
    $actual = (Get-FileHash -Algorithm SHA256 $File).Hash.ToLowerInvariant()
    if ($expected -ne $actual) { throw "Checksum mismatch for $File (expected $expected, got $actual)" }
    Write-Host 'Checksum OK' -ForegroundColor Green
} else {
    Write-Warning "No $shaFile found; skipping checksum verification."
}
```

If the sidecar exists, a mismatch stops the restore. A missing sidecar produces a warning and skips checksum verification. A successful checksum only establishes agreement with the supplied checksum file.

[restore-db.ps1 · L62–79](../../../scripts/restore-db.ps1#L62-L79)

```powershell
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
```

For the wallet the script recomputes each balance from signed ledger entries and checks for failed migrations. For notifications it checks migrations and counts inbox items, mock emails and processed events. The [verification step](../../../scripts/restore-db.ps1#L81-L95) uses a search path that also supports older wallet dumps.

## What to check

Review the [target guard](../../../scripts/restore-db.ps1#L23-L38) and confirm the scratch name before running a restore. The script checks selected invariants. Compare counts against expected records and test key-dependent reads before treating a restored copy as usable.

---

Previous · [Logical backups with pg_dump](logical-backups.md) · Next · [Write-ahead logs and archiving](wal-archiving.md)
