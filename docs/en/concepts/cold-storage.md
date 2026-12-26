# Old audit months in object storage

**English** · [ภาษาไทย](../../th/concepts/cold-storage.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Data protection and integrity

## How can old audit rows leave the database without anybody changing them unseen?

The audit log only grows, and rows that nobody reads make every backup larger. A job writes a whole month to a file in object storage and drops its partition. The storage refuses to delete the file for years, and the database keeps the fingerprint.

```mermaid
flowchart TD
    N0["Month is older than the limit"] --> N1["check each row"] --> N2["write file"] --> N3["read it back and compare"]
    N3 --> N4["same"] --> N5["drop partition"]
    N3 --> N6["different"] --> N7["month stays"]
```

## How the wallet implements it

[AuditArchiveUseCase.java · L93–123](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditArchiveUseCase.java#L93-L123)

```java
private boolean move(YearMonth month) throws IOException {
    if (repository.countUnsealed(month) > 0) {
        log.warn("Audit rows of {} are not sealed yet; the month stays in the database", month);
        return false;
    }
    Path file = Files.createTempFile("audit-" + month, ".ndjson.gz");
    try {
        ArchivedMonth archive = write(month, file);
        if (archive == null) {
            repository.dropEmptyPartition(month);
            return false;
        }
        store.put(
                archive.objectKey(),
                file,
                Instant.now(clock).atOffset(ZoneOffset.UTC).plus(retention).toInstant());
        if (!check(archive, row -> {})) {
            throw new IOException("The archive of " + month + " is not what was uploaded");
        }
        repository.replacePartition(archive, seals.seal(archive));
        log.info(
                "Moved {} audit rows of {} to {} ({} bytes)",
                archive.rows(),
                month,
                archive.objectKey(),
                archive.sizeBytes());
        return true;
    } finally {
        Files.deleteIfExists(file);
    }
}
```

The order matters. The partition goes only after the file was read back and compared with what was written. If anything fails before that, both copies exist, and the next run repeats it.

[AuditArchiveUseCase.java · L131–145](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditArchiveUseCase.java#L131-L145)

```java
    while (!(batch = repository.findOfMonth(month, after, BATCH_SIZE)).isEmpty()) {
        for (AuditChainRow row : batch) {
            if (!segment.accept(row)) {
                // Archiving it would hide the damage: the original would be gone.
                throw new IOException("Audit row " + row.chainSeq() + " is damaged; " + month + " stays");
            }
            writer.write(row);
        }
        after = batch.getLast().chainSeq();
    }
}
if (segment.rows() == 0) {
    return null;
}
String sha256 = writer.sha256Hex();
```

Each row is checked against the hash chain while it is written. Archiving a damaged row would hide the damage, because the original would be gone. The SHA-256 of the file is part of its name.

## What to check

Start Compose with docker-compose.archive.yml and follow [the operations guide](../../operations.md). Change one byte of a downloaded file and compare the result with the fingerprint. Dropping a partition returns the disk space at once, which deleting rows does not.

---

Previous · [Passkeys (WebAuthn)](passkeys.md) · Next · [GitOps with Argo CD](gitops.md)
