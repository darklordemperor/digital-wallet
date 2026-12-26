package com.example.wallet.audit.application.usecase;

import com.example.wallet.audit.api.AuditArchive;
import com.example.wallet.audit.application.port.out.AuditArchiveRepository;
import com.example.wallet.audit.application.port.out.AuditArchiveRepository.Sealed;
import com.example.wallet.audit.application.port.out.AuditArchiveStore;
import com.example.wallet.audit.application.port.out.AuditChainHasher;
import com.example.wallet.audit.domain.model.ArchivedMonth;
import com.example.wallet.audit.domain.model.AuditChainRow;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.Period;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Moves old months of the audit log to object storage. In this order, so that a crash at any point loses nothing: write
 * the file, upload it, read it back and check it, and only then record it and drop the partition in one transaction. A
 * run that was interrupted starts again; the file has the same content and the same name.
 */
@Service
public class AuditArchiveUseCase implements AuditArchive {

    static final int BATCH_SIZE = 1000;

    private static final Logger log = LoggerFactory.getLogger(AuditArchiveUseCase.class);

    private final AuditArchiveRepository repository;
    private final AuditArchiveStore store;
    private final AuditChainHasher hasher;
    private final ArchiveSeals seals;
    private final Clock clock;
    private final int keepMonths;
    private final Period retention;

    public AuditArchiveUseCase(
            AuditArchiveRepository repository,
            AuditArchiveStore store,
            AuditChainHasher hasher,
            ArchiveSeals seals,
            Clock clock,
            @Value("${wallet.audit-archive.keep-months:12}") int keepMonths,
            @Value("${wallet.audit-archive.retention:P5Y}") Period retention) {
        if (keepMonths < 1) {
            throw new IllegalStateException("wallet.audit-archive.keep-months must be at least 1");
        }
        this.repository = repository;
        this.store = store;
        this.hasher = hasher;
        this.seals = seals;
        this.clock = clock;
        this.keepMonths = keepMonths;
        this.retention = retention;
    }

    /** Returns how many months were moved. Stops at the first one that fails; the next run tries it again. */
    public int run() throws IOException {
        int moved = 0;
        YearMonth limit = YearMonth.now(clock.withZone(ZoneOffset.UTC)).minusMonths(keepMonths);
        for (YearMonth month : repository.monthsBefore(limit)) {
            try {
                if (move(month)) {
                    moved++;
                }
            } catch (DataAccessException ex) {
                // Every instance runs this at the same time. Then the first one wins, and the partition is gone for the
                // others.
                if (repository.monthsBefore(limit).contains(month)) {
                    throw ex;
                }
                log.info("Another instance moved the audit rows of {}", month);
            }
        }
        return moved;
    }

    @SuppressWarnings("java:S5443") // Java creates temporary files that only this user may read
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

    private ArchivedMonth write(YearMonth month, Path file) throws IOException {
        ChainSegmentCheck segment = new ChainSegmentCheck(hasher);
        AuditArchiveFile.Writer writer = new AuditArchiveFile.Writer(Files.newOutputStream(file));
        try (writer) {
            long after = 0;
            List<AuditChainRow> batch;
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
        return new ArchivedMonth(
                month,
                "audit-logs/" + month + "/" + sha256 + ".ndjson.gz",
                sha256,
                segment.rows(),
                Files.size(file),
                segment.ranges(),
                Instant.now(clock));
    }

    /** Reads the file from the storage. True if it is the one that was archived and every row is as it was sealed. */
    @SuppressWarnings("java:S5443") // as above
    private boolean check(ArchivedMonth archive, Consumer<AuditChainRow> rows) throws IOException {
        ChainSegmentCheck segment = new ChainSegmentCheck(hasher);
        boolean[] damaged = {false};
        String sha256;
        // First the whole download, then the check: a connection that breaks must not look like a changed file.
        Path directory = Files.createTempDirectory("audit-archive");
        Path file = directory.resolve("file");
        try {
            if (!store.get(archive.objectKey(), file)) {
                log.error("The archive {} is missing in the storage", archive.objectKey());
                return false;
            }
            try (InputStream in = Files.newInputStream(file)) {
                sha256 = AuditArchiveFile.read(in, row -> {
                    damaged[0] |= !segment.accept(row);
                    rows.accept(row);
                });
            } catch (IOException | RuntimeException ex) {
                log.error("The archive {} is not readable", archive.objectKey(), ex);
                return false;
            }
        } finally {
            Files.deleteIfExists(file);
            Files.delete(directory);
        }
        return !damaged[0]
                && sha256.equals(archive.sha256())
                && segment.rows() == archive.rows()
                && segment.ranges().equals(archive.ranges());
    }

    @Override
    public List<ArchiveMonth> months() {
        return repository.findAll().stream()
                .map(Sealed::month)
                .map(m -> new ArchiveMonth(m.month(), m.rows(), m.sizeBytes(), m.archivedAt()))
                .toList();
    }

    @Override
    public ArchiveContent read(YearMonth month, UUID entityId, int limit) throws IOException {
        Sealed sealed = repository
                .find(month)
                .orElseThrow(() -> new ResourceNotFoundException("ARCHIVE_NOT_FOUND", "This month is not archived."));
        Deque<AuditChainRow> newest = new ArrayDeque<>();
        boolean intact = seals.isValid(sealed)
                && check(sealed.month(), row -> {
                    if (entityId == null || entityId.equals(row.entityId())) {
                        newest.addFirst(row);
                        if (newest.size() > limit) {
                            newest.removeLast();
                        }
                    }
                });
        if (!intact) {
            log.error("The archive of the audit log of {} was changed", month);
            return new ArchiveContent(month, false, 0, List.of());
        }
        return new ArchiveContent(
                month,
                true,
                sealed.month().rows(),
                newest.stream().map(AuditArchiveUseCase::entry).toList());
    }

    private static ArchiveEntry entry(AuditChainRow row) {
        return new ArchiveEntry(
                row.id(),
                row.actorUserId(),
                row.action(),
                row.entityType(),
                row.entityId(),
                row.requestId(),
                row.metadataJson(),
                row.createdAt());
    }
}
