package com.example.wallet.interbank.adapter.in.web;

import com.example.wallet.interbank.application.usecase.CreateBankTransferUseCase;
import com.example.wallet.interbank.application.usecase.CreateBankTransferUseCase.Command;
import com.example.wallet.interbank.application.usecase.SettleBankTransfersUseCase;
import com.example.wallet.interbank.domain.model.BankTransfer;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import com.example.wallet.transfer.api.TransferConfirmation.OtpRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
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
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Bank transfers", description = "Transfers to another bank, which end some time after the request")
class BankTransferController {

    private final CreateBankTransferUseCase bankTransfers;
    private final SettleBankTransfersUseCase settle;

    BankTransferController(CreateBankTransferUseCase bankTransfers, SettleBankTransfersUseCase settle) {
        this.bankTransfers = bankTransfers;
        this.settle = settle;
    }

    @PostMapping("/bank-transfers")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Send money to another bank. 202: it has left the wallet, the other bank has not answered yet")
    BankTransferResponse create(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            @Valid @RequestBody BankTransferRequest request) {
        return BankTransferResponse.from(bankTransfers.create(
                user.userId(),
                new Command(
                        idempotencyKey,
                        request.accountNumber(),
                        request.amount(),
                        request.note(),
                        request.otp(),
                        request.otpChallengeId(),
                        MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY))));
    }

    @PostMapping("/bank-transfers/otp")
    @Operation(
            summary = "Send a one-time code for a transfer to another bank, or say that the authenticator app has it")
    OtpRequest requestOtp(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody BankTransferOtpRequest request) {
        return bankTransfers.requestOtp(user.userId(), request.accountNumber(), request.amount());
    }

    @GetMapping("/bank-transfers")
    @Operation(summary = "My latest transfers to another bank")
    List<BankTransferResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return bankTransfers.findRecent(user.userId()).stream()
                .map(BankTransferResponse::from)
                .toList();
    }

    @GetMapping("/bank-transfers/{id}")
    @Operation(summary = "One of my transfers to another bank")
    BankTransferResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        return BankTransferResponse.from(bankTransfers.get(user.userId(), id));
    }

    @PostMapping("/webhooks/bank-transfers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "The other bank says that a transfer has changed. Only makes this application ask for its state")
    void changed(@Valid @RequestBody BankTransferChanged changed) {
        settle.wake(changed.id());
    }

    record BankTransferRequest(
            @NotBlank @Size(max = 20) String accountNumber,

            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal amount,

            @Size(max = 255) String note,
            @Size(max = 16) String otp,
            UUID otpChallengeId) {}

    record BankTransferOtpRequest(
            @NotBlank @Size(max = 20) String accountNumber,

            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal amount) {}

    record BankTransferChanged(@NotNull UUID id) {}

    record BankTransferResponse(
            UUID id,
            String accountDisplay,
            BigDecimal amount,
            String note,
            BankTransfer.Status status,
            String failureReason,
            Instant createdAt,
            Instant finishedAt) {

        static BankTransferResponse from(BankTransfer transfer) {
            return new BankTransferResponse(
                    transfer.id(),
                    transfer.accountDisplay(),
                    transfer.amount(),
                    transfer.note(),
                    transfer.status(),
                    transfer.failureReason(),
                    transfer.createdAt(),
                    transfer.finishedAt());
        }
    }
}
