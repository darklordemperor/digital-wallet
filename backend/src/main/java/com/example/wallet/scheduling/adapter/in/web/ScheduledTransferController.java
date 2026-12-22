package com.example.wallet.scheduling.adapter.in.web;

import com.example.wallet.recipient.adapter.in.web.RecipientInput;
import com.example.wallet.recipient.application.usecase.RecipientDirectory;
import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.scheduling.application.usecase.ManageScheduledTransfersUseCase;
import com.example.wallet.scheduling.domain.model.ScheduledTransfer;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/scheduled-transfers")
@Tag(name = "Scheduled transfers", description = "One-time or recurring transfers executed by the server")
public class ScheduledTransferController {

    private final ManageScheduledTransfersUseCase useCase;
    private final RecipientDirectory recipientDirectory;

    public ScheduledTransferController(ManageScheduledTransfersUseCase useCase, RecipientDirectory recipientDirectory) {
        this.useCase = useCase;
        this.recipientDirectory = recipientDirectory;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Schedule a transfer (ONCE, DAILY, WEEKLY, MONTHLY) starting at startAt (UTC instant)")
    public ScheduledTransferResponse create(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody CreateRequest request) {
        RecipientRef recipient = request.recipient() != null
                ? recipientDirectory.normalize(
                        request.recipient().type(),
                        request.recipient().bankCode(),
                        request.recipient().value())
                : recipientDirectory.normalize(RecipientRef.Type.EMAIL, null, request.recipientEmail());
        ScheduledTransfer created = useCase.create(
                user.userId(),
                recipient,
                request.amount(),
                request.note(),
                request.frequency(),
                request.startAt(),
                request.otp(),
                requestId());
        return toResponse(created);
    }

    @GetMapping
    @Operation(summary = "List my scheduled transfers, newest first (max 100)")
    public List<ScheduledTransferResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return useCase.list(user.userId()).stream().map(this::toResponse).toList();
    }

    @PostMapping("/{id}/pause")
    @Operation(summary = "Pause an active schedule (idempotent)")
    public ScheduledTransferResponse pause(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        return toResponse(useCase.pause(user.userId(), id, requestId()));
    }

    @PostMapping("/{id}/resume")
    @Operation(summary = "Resume a paused schedule at its next future occurrence (idempotent)")
    public ScheduledTransferResponse resume(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        return toResponse(useCase.resume(user.userId(), id, requestId()));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Cancel a schedule (idempotent; the row is kept with status CANCELLED)")
    public ScheduledTransferResponse cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        return toResponse(useCase.cancel(user.userId(), id, requestId()));
    }

    private ScheduledTransferResponse toResponse(ScheduledTransfer s) {
        RecipientRef recipient = s.recipient();
        return new ScheduledTransferResponse(
                s.id(),
                recipient.type() == RecipientRef.Type.EMAIL ? recipient.value() : null,
                recipient.type(),
                recipient.bankCode(),
                recipientDirectory.display(recipient),
                s.amount(),
                s.note(),
                s.frequency(),
                s.startAt(),
                s.nextRunAt(),
                s.status(),
                s.runCount(),
                s.lastRunAt(),
                s.lastErrorCode(),
                s.createdAt());
    }

    private static String requestId() {
        return MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
    }

    /** Exactly one of {@code recipient} and {@code recipientEmail} must be given. */
    public record CreateRequest(
            @Valid RecipientInput recipient,

            @Email @Size(max = 255) String recipientEmail,

            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal amount,

            @Size(max = 255) String note,
            @Size(max = 16) String otp,
            @NotNull ScheduledTransfer.Frequency frequency,
            @NotNull Instant startAt) {

        @AssertTrue(message = "give either recipient or recipientEmail")
        public boolean isExactlyOneRecipient() {
            boolean hasEmail = recipientEmail != null && !recipientEmail.isBlank();
            return (recipient != null) != hasEmail;
        }
    }

    /**
     * @param recipientEmail set only for email-addressed schedules
     * @param recipientDisplay masked label of the recipient address
     */
    public record ScheduledTransferResponse(
            UUID id,
            String recipientEmail,
            RecipientRef.Type recipientType,
            String recipientBankCode,
            String recipientDisplay,
            BigDecimal amount,
            String note,
            ScheduledTransfer.Frequency frequency,
            Instant startAt,
            Instant nextRunAt,
            ScheduledTransfer.Status status,
            int runCount,
            Instant lastRunAt,
            String lastErrorCode,
            Instant createdAt) {}
}
