package com.example.wallet.audit.application.port.out;

import com.example.wallet.audit.domain.model.ArchivedMonth;
import com.example.wallet.audit.domain.model.AuditChainRow;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

public interface AuditArchiveRepository {

    /** With the seal as it is stored; the caller has to check it. */
    @SuppressWarnings("java:S6218") // never compared, so the arrays need no equals
    record Sealed(ArchivedMonth month, byte[] seal) {}

    /** Months before {@code limit} that still have a partition, the oldest first. */
    List<YearMonth> monthsBefore(YearMonth limit);

    long countUnsealed(YearMonth month);

    /** Rows of one month in chain order. */
    List<AuditChainRow> findOfMonth(YearMonth month, long afterSeq, int limit);

    /**
     * Records the archive and removes the partition, in one transaction. Fails if the partition does not have exactly
     * the rows of the archive, or if it is in use: waiting for the lock would hold up every new audit row.
     */
    void replacePartition(ArchivedMonth month, byte[] seal);

    /** Removes the partition of a month without rows. */
    void dropEmptyPartition(YearMonth month);

    List<Sealed> findAll();

    Optional<Sealed> find(YearMonth month);
}
