package com.example.wallet.scheduling.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.usecase.StepUpPolicy;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.recipient.application.usecase.RecipientDirectory;
import com.example.wallet.recipient.domain.exception.SelfTransferNotAllowedException;
import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.scheduling.application.port.out.ScheduledTransferRepository;
import com.example.wallet.scheduling.domain.exception.ScheduledTransferStateException;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer.Frequency;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer.Status;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Create, list, pause, resume, and cancel the caller's own scheduled transfers. */
@Service
public class ManageScheduledTransfersUseCase {

    public static final int MAX_OPEN_SCHEDULES = 20;
    static final Duration START_GRACE = Duration.ofMinutes(1);
    static final Duration MAX_START_AHEAD = Duration.ofDays(366);
    private static final int LIST_LIMIT = 100;

    private final ScheduledTransferRepository scheduledTransferRepository;
    private final RecipientDirectory recipientDirectory;
    private final AuditLogRepository auditLogRepository;
    private final Clock clock;
    private final StepUpPolicy stepUpPolicy;

    public ManageScheduledTransfersUseCase(
            ScheduledTransferRepository scheduledTransferRepository,
            RecipientDirectory recipientDirectory,
            AuditLogRepository auditLogRepository,
            Clock clock,
            StepUpPolicy stepUpPolicy) {
        this.stepUpPolicy = stepUpPolicy;
        this.scheduledTransferRepository = scheduledTransferRepository;
        this.recipientDirectory = recipientDirectory;
        this.auditLogRepository = auditLogRepository;
        this.clock = clock;
    }

    /** {@code recipient} must already be normalized ({@link RecipientDirectory#normalize}). */
    @Transactional
    public ScheduledTransfer create(
            UUID ownerUserId,
            RecipientRef recipient,
            BigDecimal rawAmount,
            String rawNote,
            Frequency frequency,
            Instant requestedStartAt,
            String otp,
            String requestId) {
        Instant now = Instant.now(clock);
        // A start a few seconds in the past ("now" from a slow client) runs on the next tick.
        if (requestedStartAt.isBefore(now.minus(START_GRACE))) {
            throw new InvalidInputException("startAt must not be in the past");
        }
        if (requestedStartAt.isAfter(now.plus(MAX_START_AHEAD))) {
            throw new InvalidInputException("startAt must be within one year");
        }
        Instant startAt = requestedStartAt.isBefore(now) ? now : requestedStartAt;
        BigDecimal amount = RequestHashUtil.normalizeMoney(rawAmount);
        String note = rawNote != null && !rawNote.isBlank() ? rawNote.trim() : null;

        // Validated now for fast feedback; every run resolves the address again through TransferUseCase, so an alias
        // that is unlinked or moves to another wallet later is honored (or fails) at run time.
        User recipientUser = recipientDirectory.resolve(recipient).user();
        if (recipientUser.id().equals(ownerUserId)) {
            throw new SelfTransferNotAllowedException();
        }
        // Runs execute without the user present, so a large schedule needs the step-up code when it is created.
        stepUpPolicy.check(ownerUserId, amount, otp);
        if (scheduledTransferRepository.countOpenByOwner(ownerUserId) >= MAX_OPEN_SCHEDULES) {
            throw new ScheduledTransferStateException(
                    "SCHEDULE_LIMIT_REACHED",
                    "You can have at most " + MAX_OPEN_SCHEDULES + " active or paused scheduled transfers.");
        }

        ScheduledTransfer created =
                scheduledTransferRepository.insert(ownerUserId, recipient, amount, note, frequency, startAt);
        audit(ownerUserId, "SCHEDULED_TRANSFER_CREATED", created, requestId);
        return created;
    }

    @Transactional(readOnly = true)
    public List<ScheduledTransfer> list(UUID ownerUserId) {
        return scheduledTransferRepository.findByOwner(ownerUserId, LIST_LIMIT);
    }

    @Transactional
    public ScheduledTransfer pause(UUID ownerUserId, UUID id, String requestId) {
        ScheduledTransfer s = lockOwned(ownerUserId, id);
        if (s.status() == Status.PAUSED) {
            return s;
        }
        requireStatus(s, Status.ACTIVE, "Only active schedules can be paused.");
        return transition(s, Status.PAUSED, s.nextRunAt(), "SCHEDULED_TRANSFER_PAUSED", requestId);
    }

    @Transactional
    public ScheduledTransfer resume(UUID ownerUserId, UUID id, String requestId) {
        ScheduledTransfer s = lockOwned(ownerUserId, id);
        if (s.status() == Status.ACTIVE) {
            return s;
        }
        requireStatus(s, Status.PAUSED, "Only paused schedules can be resumed.");
        // Occurrences missed while paused are skipped, not replayed.
        Instant next = ScheduledTransfer.nextOccurrenceAfter(s.frequency(), s.startAt(), Instant.now(clock))
                .orElseThrow(() -> new ScheduledTransferStateException(
                        "SCHEDULE_EXPIRED", "This one-time transfer's date has passed; create a new one."));
        return transition(s, Status.ACTIVE, next, "SCHEDULED_TRANSFER_RESUMED", requestId);
    }

    @Transactional
    public ScheduledTransfer cancel(UUID ownerUserId, UUID id, String requestId) {
        ScheduledTransfer s = lockOwned(ownerUserId, id);
        if (s.status() == Status.CANCELLED) {
            return s;
        }
        if (s.status() == Status.COMPLETED) {
            throw new ScheduledTransferStateException(
                    "SCHEDULE_NOT_CANCELLABLE", "Completed schedules cannot be cancelled.");
        }
        return transition(s, Status.CANCELLED, null, "SCHEDULED_TRANSFER_CANCELLED", requestId);
    }

    private ScheduledTransfer lockOwned(UUID ownerUserId, UUID id) {
        // Someone else's schedule is reported as missing, not forbidden, so ids cannot be probed.
        return scheduledTransferRepository
                .findByIdAndOwnerForUpdate(id, ownerUserId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("SCHEDULED_TRANSFER_NOT_FOUND", "Scheduled transfer not found."));
    }

    private static void requireStatus(ScheduledTransfer s, Status expected, String message) {
        if (s.status() != expected) {
            throw new ScheduledTransferStateException("SCHEDULE_INVALID_STATE", message);
        }
    }

    private ScheduledTransfer transition(
            ScheduledTransfer s, Status status, Instant nextRunAt, String action, String requestId) {
        scheduledTransferRepository.updateState(
                s.id(), status, nextRunAt, s.runCount(), s.lastRunAt(), s.lastErrorCode());
        ScheduledTransfer updated = new ScheduledTransfer(
                s.id(),
                s.ownerUserId(),
                s.recipient(),
                s.amount(),
                s.note(),
                s.frequency(),
                s.startAt(),
                nextRunAt,
                status,
                s.runCount(),
                s.lastRunAt(),
                s.lastErrorCode(),
                s.createdAt(),
                Instant.now(clock));
        audit(s.ownerUserId(), action, updated, requestId);
        return updated;
    }

    private void audit(UUID actor, String action, ScheduledTransfer s, String requestId) {
        String metadata = "{\"frequency\":\"" + s.frequency() + "\",\"amount\":\""
                + s.amount().toPlainString() + "\",\"status\":\"" + s.status() + "\"}";
        auditLogRepository.insert(new AuditLog(actor, action, "SCHEDULED_TRANSFER", s.id(), requestId, metadata));
    }
}
