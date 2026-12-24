package com.example.wallet.payment.adapter.in.web;

import com.example.wallet.payment.application.usecase.TopupResult;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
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
@RequestMapping("/api/v1/topups")
@Validated
@Tag(name = "Topups", description = "Simulated wallet top-ups with idempotency")
public class TopupController {

    private final TopupUseCase topupUseCase;

    public TopupController(TopupUseCase topupUseCase) {
        this.topupUseCase = topupUseCase;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Top up the authenticated user's wallet")
    public TopupResponse topup(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @Parameter(description = "Unique key to ensure idempotent top-up", required = true)
                    @RequestHeader("Idempotency-Key")
                    @NotBlank
                    @Size(max = 128)
                    String idempotencyKey,
            @Valid @RequestBody TopupRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        TopupResult result =
                topupUseCase.execute(authenticatedUser.userId(), idempotencyKey, request.amount(), requestId);
        return new TopupResponse(
                result.topupId(),
                result.walletId(),
                result.amount(),
                result.balanceAfter(),
                result.status(),
                result.createdAt());
    }

    public record TopupRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal amount) {}

    public record TopupResponse(
            UUID topupId,
            UUID walletId,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String status,
            Instant createdAt) {}
}
