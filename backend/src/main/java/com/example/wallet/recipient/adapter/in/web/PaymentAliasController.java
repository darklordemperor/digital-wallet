package com.example.wallet.recipient.adapter.in.web;

import com.example.wallet.recipient.api.RecipientInput;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.recipient.application.usecase.ManagePaymentAliasesUseCase;
import com.example.wallet.recipient.application.usecase.RecipientsUseCase;
import com.example.wallet.recipient.domain.model.PaymentAlias;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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

/** Phone numbers and bank accounts that receive money for the signed-in user's wallet. */
@RestController
@RequestMapping("/api/v1/me/aliases")
@Tag(name = "Account", description = "Settings of the signed-in user")
public class PaymentAliasController {

    private final ManagePaymentAliasesUseCase managePaymentAliasesUseCase;
    private final RecipientsUseCase recipientsUseCase;

    public PaymentAliasController(
            ManagePaymentAliasesUseCase managePaymentAliasesUseCase, RecipientsUseCase recipientsUseCase) {
        this.managePaymentAliasesUseCase = managePaymentAliasesUseCase;
        this.recipientsUseCase = recipientsUseCase;
    }

    @GetMapping
    @Operation(summary = "List phone numbers and bank accounts linked to my wallet")
    public List<AliasResponse> listAliases(@AuthenticationPrincipal AuthenticatedUser user) {
        return managePaymentAliasesUseCase.list(user.userId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Link a PromptPay phone or bank account to my wallet (mock: ownership is not verified)")
    public AliasResponse linkAlias(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody RecipientInput request) {
        PaymentAlias alias = managePaymentAliasesUseCase.link(
                user.userId(), request.type(), request.bankCode(), request.value(), requestId());
        return toResponse(alias);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Unlink a phone number or bank account")
    public void unlinkAlias(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        managePaymentAliasesUseCase.unlink(user.userId(), id, requestId());
    }

    private AliasResponse toResponse(PaymentAlias alias) {
        RecipientRef ref = alias.ref();
        return new AliasResponse(
                alias.id(), ref.type(), ref.bankCode(), ref.value(), recipientsUseCase.display(ref), alias.createdAt());
    }

    private static String requestId() {
        return MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
    }

    public record AliasResponse(
            UUID id, RecipientRef.Type type, String bankCode, String value, String display, Instant createdAt) {}
}
