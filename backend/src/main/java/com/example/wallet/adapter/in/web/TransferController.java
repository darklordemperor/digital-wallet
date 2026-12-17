package com.example.wallet.adapter.in.web;

import com.example.wallet.application.usecase.TransferResult;
import com.example.wallet.application.usecase.TransferUseCase;
import com.example.wallet.config.RequestIdFilter;
import com.example.wallet.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

    public TransferController(TransferUseCase transferUseCase) {
        this.transferUseCase = transferUseCase;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Transfer funds to another user by email")
    public TransferResponse transfer(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Parameter(description = "Unique key to ensure idempotent transfer", required = true)
                    @RequestHeader("Idempotency-Key")
                    @NotBlank
                    @Size(max = 128)
                    String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        TransferResult result = transferUseCase.execute(
                authenticatedUser.userId(),
                idempotencyKey,
                request.recipientEmail(),
                request.amount(),
                request.note(),
                requestId);
        return new TransferResponse(
                result.transferId(),
                result.fromWalletId(),
                result.toWalletId(),
                result.recipientEmail(),
                result.amount(),
                result.balanceAfter(),
                result.note(),
                result.status(),
                result.createdAt());
    }

    public record TransferRequest(
            @NotBlank @Email @Size(max = 255) String recipientEmail,

            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal amount,

            @Size(max = 255) String note) {}

    public record TransferResponse(
            UUID transferId,
            UUID fromWalletId,
            UUID toWalletId,
            String recipientEmail,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String note,
            String status,
            Instant createdAt) {}
}
