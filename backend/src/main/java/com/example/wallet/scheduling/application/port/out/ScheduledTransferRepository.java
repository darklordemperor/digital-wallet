package com.example.wallet.scheduling.application.port.out;

import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScheduledTransferRepository {

    ScheduledTransfer insert(
            UUID ownerUserId,
            RecipientRef recipient,
            BigDecimal amount,
            String note,
            ScheduledTransfer.Frequency frequency,
            Instant startAt);

    List<ScheduledTransfer> findByOwner(UUID ownerUserId, int limit);

    int countOpenByOwner(UUID ownerUserId);

    Optional<ScheduledTransfer> findByIdAndOwnerForUpdate(UUID id, UUID ownerUserId);

    /** Ids of ACTIVE schedules due at {@code now}, oldest first. Not locked: each run re-locks its row. */
    List<UUID> findDueIds(Instant now, int limit);

    /** Locks the row if it is still ACTIVE and due; skips rows another worker holds. */
    Optional<ScheduledTransfer> lockIfDue(UUID id, Instant now);

    void updateState(
            UUID id,
            ScheduledTransfer.Status status,
            Instant nextRunAt,
            int runCount,
            Instant lastRunAt,
            String lastErrorCode);
}
