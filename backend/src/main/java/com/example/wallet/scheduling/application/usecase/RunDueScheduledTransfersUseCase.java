package com.example.wallet.scheduling.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.scheduling.application.port.out.ScheduledTransferRepository;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer.Status;
import com.example.wallet.shared.domain.exception.DomainException;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Executes due scheduled transfers. Each occurrence runs in its own transaction:
 *
 * <ol>
 *   <li>lock the schedule ({@code FOR UPDATE SKIP LOCKED}, so parallel workers never run it twice),
 *   <li>call {@link TransferUseCase} with idempotency key {@code sched-<id>-<occurrence epoch>},
 *   <li>advance {@code next_run_at} — all committed together.
 * </ol>
 *
 * <p>If the transfer is rejected (insufficient balance, frozen wallet, ...) that transaction rolls back and a
 * second one records the failure: one-time schedules become FAILED, recurring ones move on to the next occurrence.
 * Infrastructure errors leave the schedule untouched so the next tick retries the same occurrence; the
 * deterministic key makes that retry safe even if the first attempt actually committed.
 */
@Service
public class RunDueScheduledTransfersUseCase {

    private static final Logger log = LoggerFactory.getLogger(RunDueScheduledTransfersUseCase.class);
    private static final int BATCH_SIZE = 50;

    private final ScheduledTransferRepository scheduledTransferRepository;
    private final TransferUseCase transferUseCase;
    private final AuditLogRepository auditLogRepository;
    private final TransactionTemplate requiresNew;
    private final Clock clock;

    public RunDueScheduledTransfersUseCase(
            ScheduledTransferRepository scheduledTransferRepository,
            TransferUseCase transferUseCase,
            AuditLogRepository auditLogRepository,
            PlatformTransactionManager transactionManager,
            Clock clock) {
        this.scheduledTransferRepository = scheduledTransferRepository;
        this.transferUseCase = transferUseCase;
        this.auditLogRepository = auditLogRepository;
        this.requiresNew = new TransactionTemplate(transactionManager);
        this.requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    public record RunSummary(int succeeded, int failed, int skipped) {}

    public RunSummary runDue() {
        Instant now = Instant.now(clock);
        List<UUID> dueIds = scheduledTransferRepository.findDueIds(now, BATCH_SIZE);
        int succeeded = 0;
        int failed = 0;
        int skipped = 0;
        for (UUID id : dueIds) {
            Outcome outcome = runOne(id, now);
            if (outcome == Outcome.SUCCEEDED) {
                succeeded++;
            } else if (outcome == Outcome.FAILED) {
                failed++;
            } else {
                skipped++;
            }
        }
        if (!dueIds.isEmpty()) {
            log.info("Scheduled transfers run: {} succeeded, {} failed, {} skipped", succeeded, failed, skipped);
        }
        return new RunSummary(succeeded, failed, skipped);
    }

    private enum Outcome {
        SUCCEEDED,
        FAILED,
        SKIPPED
    }

    private Outcome runOne(UUID id, Instant now) {
        try {
            Outcome outcome = requiresNew.execute(status -> {
                ScheduledTransfer s =
                        scheduledTransferRepository.lockIfDue(id, now).orElse(null);
                if (s == null) {
                    return Outcome.SKIPPED; // taken by another worker, paused, or cancelled meanwhile
                }
                Instant occurrence = s.nextRunAt();
                transferUseCase.execute(
                        s.ownerUserId(),
                        idempotencyKey(s, occurrence),
                        s.recipient(),
                        s.amount(),
                        s.note(),
                        "sched-" + s.id());
                advance(s, now, s.runCount() + 1, null);
                return Outcome.SUCCEEDED;
            });
            return outcome == null ? Outcome.SKIPPED : outcome;
        } catch (DomainException rejected) {
            return recordFailure(id, now, rejected.getCode());
        } catch (RuntimeException ex) {
            log.error("Scheduled transfer {} hit an infrastructure error; will retry next tick", id, ex);
            return Outcome.SKIPPED;
        }
    }

    private Outcome recordFailure(UUID id, Instant now, String errorCode) {
        Outcome outcome = requiresNew.execute(status -> {
            ScheduledTransfer s = scheduledTransferRepository.lockIfDue(id, now).orElse(null);
            if (s == null) {
                return Outcome.SKIPPED;
            }
            advance(s, now, s.runCount(), errorCode);
            auditLogRepository.insert(new AuditLog(
                    s.ownerUserId(),
                    "SCHEDULED_TRANSFER_FAILED",
                    "SCHEDULED_TRANSFER",
                    s.id(),
                    "sched-" + s.id(),
                    "{\"occurrence\":\"" + s.nextRunAt() + "\",\"errorCode\":\"" + errorCode + "\"}"));
            return Outcome.FAILED;
        });
        return outcome == null ? Outcome.SKIPPED : outcome;
    }

    /** Moves to the next occurrence after {@code now} (missed ones are skipped), or finishes the schedule. */
    private void advance(ScheduledTransfer s, Instant now, int runCount, String errorCode) {
        Instant next = ScheduledTransfer.nextOccurrenceAfter(s.frequency(), s.startAt(), now)
                .orElse(null);
        Status status;
        if (next != null) {
            status = Status.ACTIVE;
        } else {
            status = errorCode == null ? Status.COMPLETED : Status.FAILED;
        }
        scheduledTransferRepository.updateState(s.id(), status, next, runCount, now, errorCode);
    }

    static String idempotencyKey(ScheduledTransfer s, Instant occurrence) {
        return "sched-" + s.id() + "-" + occurrence.getEpochSecond();
    }
}
