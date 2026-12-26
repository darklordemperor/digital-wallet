package com.example.wallet.audit.api;

import java.io.IOException;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;

/** Old months of the audit log, which are in object storage and no longer in the database. */
public interface AuditArchive {

    record ArchiveMonth(YearMonth month, long rows, long sizeBytes, Instant archivedAt) {}

    record ArchiveEntry(
            UUID id,
            UUID actorUserId,
            String action,
            String entityType,
            UUID entityId,
            String requestId,
            String metadata,
            Instant createdAt) {}

    /**
     * @param intact the file is exactly the one that was archived, and every row of it is as it was sealed
     * @param entries empty if it is not intact
     */
    record ArchiveContent(YearMonth month, boolean intact, long rowsChecked, List<ArchiveEntry> entries) {}

    List<ArchiveMonth> months();

    /** Reads the whole file, checks it, and returns the newest rows, of one entity if {@code entityId} is given. */
    ArchiveContent read(YearMonth month, UUID entityId, int limit) throws IOException;
}
