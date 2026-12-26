package com.example.wallet.transfer.adapter.in.web;

import com.example.wallet.recipient.api.RecipientDirectory;
import com.example.wallet.recipient.api.RecipientInput;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import com.example.wallet.transfer.api.TransferConfirmation.OtpRequest;
import com.example.wallet.transfer.api.TransferResult;
import com.example.wallet.transfer.application.usecase.GetTransferReceiptUseCase;
import com.example.wallet.transfer.application.usecase.TransferOtpService;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transfers")
@Validated
@Tag(name = "Transfers", description = "Concurrency-safe peer-to-peer wallet transfers")
public class TransferController {

    private final TransferUseCase transferUseCase;
    private final RecipientDirectory recipientDirectory;
    private final TransferOtpService transferOtpService;
    private final GetTransferReceiptUseCase getTransferReceiptUseCase;

    public TransferController(
            TransferUseCase transferUseCase,
            RecipientDirectory recipientDirectory,
            TransferOtpService transferOtpService,
            GetTransferReceiptUseCase getTransferReceiptUseCase) {
        this.getTransferReceiptUseCase = getTransferReceiptUseCase;
        this.transferOtpService = transferOtpService;
        this.transferUseCase = transferUseCase;
        this.recipientDirectory = recipientDirectory;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Transfer funds by PromptPay phone, bank account (recipient) or email (recipientEmail)")
    public TransferResponse transfer(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Parameter(description = "Unique key to ensure idempotent transfer", required = true)
                    @RequestHeader("Idempotency-Key")
                    @NotBlank
                    @Size(max = 128)
                    String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        RecipientRef recipient = request.recipient() != null
                ? recipientDirectory.normalize(
                        request.recipient().type(),
                        request.recipient().bankCode(),
                        request.recipient().value())
                : recipientDirectory.normalize(RecipientRef.Type.EMAIL, null, request.recipientEmail());
        TransferResult result = transferUseCase.execute(
                authenticatedUser.userId(),
                idempotencyKey,
                recipient,
                request.amount(),
                request.note(),
                requestId,
                request.otp(),
                request.otpChallengeId(),
                true);
        return new TransferResponse(
                result.transferId(),
                result.fromWalletId(),
                result.toWalletId(),
                result.recipientEmail(),
                result.recipientName(),
                result.recipientDisplay(),
                result.amount(),
                result.balanceAfter(),
                result.note(),
                result.status(),
                result.createdAt());
    }

    @GetMapping("/{transferId}/receipt")
    @Operation(summary = "Receipt of a transfer I sent or received (404 for anyone else)")
    public GetTransferReceiptUseCase.Receipt receipt(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser, @PathVariable UUID transferId) {
        return getTransferReceiptUseCase.get(authenticatedUser.userId(), transferId);
    }

    @PostMapping("/otp")
    @Operation(
            summary = "Send a one-time code (mock email) for a transfer, or tell the client to use its authenticator")
    public OtpRequest requestOtp(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser, @Valid @RequestBody OtpRequestBody request) {
        RecipientRef recipient = recipientDirectory.normalize(
                request.recipient().type(),
                request.recipient().bankCode(),
                request.recipient().value());
        return transferOtpService.request(authenticatedUser.userId(), recipient, request.amount());
    }

    public record OtpRequestBody(
            @NotNull @Valid RecipientInput recipient,

            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal amount) {}

    /** Exactly one of {@code recipient} and {@code recipientEmail} must be given. */
    public record TransferRequest(
            @Valid RecipientInput recipient,

            @Email @Size(max = 255) String recipientEmail,

            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal amount,

            @Size(max = 255) String note,

            /** One-time code, needed for large amounts when 2FA is on (403 MFA_REQUIRED otherwise). */
            @Size(max = 16) String otp,

            /** From {@code POST /transfers/otp} (email code); not needed with an authenticator code. */
            UUID otpChallengeId) {

        @AssertTrue(message = "give either recipient or recipientEmail")
        public boolean isExactlyOneRecipient() {
            boolean hasEmail = recipientEmail != null && !recipientEmail.isBlank();
            return (recipient != null) != hasEmail;
        }
    }

    public record TransferResponse(
            UUID transferId,
            UUID fromWalletId,
            UUID toWalletId,
            String recipientEmail,
            String recipientName,
            String recipientDisplay,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String note,
            String status,
            Instant createdAt) {}
}
