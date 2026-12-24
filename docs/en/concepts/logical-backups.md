# Logical backups with pg_dump

**English** · [ภาษาไทย](../../th/concepts/logical-backups.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Backup and recovery

## What does the wallet backup file contain?

The backup script takes one PostgreSQL database at a time. It produces a custom-format dump and a checksum file. The wallet and notification service use different databases, so preserving both requires separate operations with separate snapshot times.

```mermaid
flowchart TD
    N0["Wallet database"] --> N1["Wallet dump and checksum"]
    N2["Notification database"] --> N3["Notification dump and checksum"]
    N4["Both applications"] --> N5["Separate key recovery plan"]
```

## How the wallet implements it

[backup-db.ps1 · L18–24](../../../scripts/backup-db.ps1#L18-L24)

```powershell
param(
    [ValidateSet('wallet', 'notification')][string]$Service = 'wallet',
    [string]$Container = $(if ($Service -eq 'wallet') { 'digital-wallet-postgres' } else { 'digital-wallet-notification-postgres' }),
    [string]$Database = $Service,
    [string]$User = $Service,
    [string]$OutDir = (Join-Path (Split-Path -Parent $PSScriptRoot) 'backups')
)
```

The service selector chooses the container, database and user. Wallet is the default. Selecting notification points to the other database. The output directory defaults to backups under the repository root.

[backup-db.ps1 · L33–41](../../../scripts/backup-db.ps1#L33-L41)

```powershell
docker exec $Container pg_dump -Fc --no-owner -U $User -d $Database -f $inContainer
if ($LASTEXITCODE -ne 0) { throw "pg_dump failed (exit $LASTEXITCODE)" }
docker cp "${Container}:$inContainer" $target
if ($LASTEXITCODE -ne 0) { throw "docker cp failed (exit $LASTEXITCODE)" }
docker exec $Container rm -f $inContainer | Out-Null

$hash = (Get-FileHash -Algorithm SHA256 $target).Hash.ToLowerInvariant()
Set-Content -Encoding ascii -Path "$target.sha256" -Value "$hash  $name"
$sizeKb = [math]::Round((Get-Item $target).Length / 1KB, 1)
```

The script runs pg_dump inside PostgreSQL, copies the result out and computes a SHA-256 checksum on the host. The checksum can reveal a change to the file. It does not show that the database will restore or that encrypted values remain readable.

## What to check

From the repository root, `.\scripts\backup-db.ps1` and `.\scripts\backup-db.ps1 -Service notification` create separate files when the databases are running. Preserve access to the corresponding encryption keys separately and validate [a scratch restore](restore-validation.md).

---

Previous · [Event retention and bounded cleanup](event-retention.md) · Next · [Scratch restores and consistency checks](restore-validation.md)
