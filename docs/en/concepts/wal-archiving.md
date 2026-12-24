# Write-ahead logs and archiving

**English** · [ภาษาไทย](../../th/concepts/wal-archiving.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Backup and recovery

## How can the wallet recover changes made after a backup?

PostgreSQL records changes in its write-ahead log, or WAL. The optional PITR configuration copies completed log segments into an archive. A physical base backup provides a starting point and a continuous sequence of log records describes later changes.

```mermaid
flowchart TD
    N0["Wallet database"] --> N1["WAL segments"] --> N2["Archive volume"]
    N3["Physical base backup"] --> N2
    N2 --> N4["Recovery copy"]
```

## How the wallet implements it

[docker-compose.pitr.yml · L20–27](../../../docker-compose.pitr.yml#L20-L27)

```yaml
command:
  - postgres
  - -c
  - archive_mode=on
  # Never overwrites a file, and the file has its final name only when it is complete. On an error PostgreSQL keeps
  # the log and tries again, so a full or missing archive fills the disk of the database: see the alert.
  - -c
  - archive_command=test ! -f /archive/wal/%f && cp %p /archive/wal/%f.tmp && sync /archive/wal/%f.tmp && mv /archive/wal/%f.tmp /archive/wal/%f
```

The overlay enables archive mode. The command copies a segment to a temporary name, synchronizes the copy and then gives it its final name. An unfinished copy should not look like a completed segment.

[docker-compose.pitr.yml · L30–33](../../../docker-compose.pitr.yml#L30-L33)

```yaml
  - -c
  - archive_timeout=60s
volumes:
  - pitr_archive:/archive
```

The configured archive timeout is 60 seconds. This encourages segment switching during light activity. It is not a guaranteed upper bound on data loss. A stalled archive, missing segment or lost host can make the recoverable point much older.

## What to check

Review [the archiving alert](../../observability/runbook.md#postgresqlarchivingfailed). A backlog can also consume database disk space. The archive volume shares the host with the source, so this setup does not protect against loss of that host.

---

Previous · [Scratch restores and consistency checks](restore-validation.md) · Next · [Physical base backups and retention](base-backups.md)
