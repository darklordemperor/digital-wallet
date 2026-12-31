package com.example.wallet.payment.adapter.in.web;

import com.example.wallet.payment.application.usecase.GetCardTopupUseCase;
import com.example.wallet.payment.application.usecase.IntentView;
import com.example.wallet.payment.application.usecase.ManageSavedCardsUseCase;
import com.example.wallet.payment.application.usecase.StartCardTopupUseCase;
import com.example.wallet.payment.application.usecase.VerifyCardTopupUseCase;
import com.example.wallet.payment.domain.model.SavedCard;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@Tag(name = "Card Top-Ups & Saved Cards", description = "Simulated 3DS credit card top-ups with signed webhooks")
public class CardTopupController {

    private final ManageSavedCardsUseCase savedCards;
    private final StartCardTopupUseCase startCardTopup;
    private final GetCardTopupUseCase getCardTopup;
    private final VerifyCardTopupUseCase verifyCardTopup;

    public CardTopupController(
            ManageSavedCardsUseCase savedCards,
            StartCardTopupUseCase startCardTopup,
            GetCardTopupUseCase getCardTopup,
            VerifyCardTopupUseCase verifyCardTopup) {
        this.savedCards = savedCards;
        this.startCardTopup = startCardTopup;
        this.getCardTopup = getCardTopup;
        this.verifyCardTopup = verifyCardTopup;
    }

    @GetMapping("/cards")
    @Operation(summary = "List my masked saved cards (max 5)")
    public List<SavedCard> listSavedCards(@AuthenticationPrincipal AuthenticatedUser user) {
        return savedCards.list(user.userId());
    }

    @DeleteMapping("/cards/{cardId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a saved card")
    public void deleteSavedCard(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID cardId) {
        savedCards.delete(user.userId(), cardId);
    }

    @PostMapping("/topups/card/intents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Initiate a credit card top-up and send a mock 3DS OTP email (does not credit yet)")
    public IntentView createIntent(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            @Valid @RequestBody CreateCardTopupRequest request) {
        return startCardTopup.execute(
                user.userId(),
                idempotencyKey,
                new StartCardTopupUseCase.CreateIntentCommand(
                        request.savedCardId(),
                        request.cardNumber(),
                        request.expMonth(),
                        request.expYear(),
                        request.cvv(),
                        request.holderName(),
                        request.amount(),
                        Boolean.TRUE.equals(request.saveCard()),
                        request.nickname()),
                MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    @GetMapping("/topups/card/intents/{intentId}")
    @Operation(summary = "Get current status of a card top-up intent")
    public IntentView getIntent(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID intentId) {
        return getCardTopup.execute(user.userId(), intentId);
    }

    @PostMapping("/topups/card/intents/{intentId}/3ds/verify")
    @Operation(summary = "Submit 3DS OTP (or simulate bank decline); mock gateway dispatches signed webhook")
    public IntentView verify3ds(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable UUID intentId,
            @Valid @RequestBody Verify3dsRequest request) {
        return verifyCardTopup.execute(
                user.userId(),
                intentId,
                request.otp(),
                Boolean.TRUE.equals(request.simulateDecline()),
                MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    public record CreateCardTopupRequest(
            UUID savedCardId,
            @Size(max = 25) String cardNumber,
            Integer expMonth,
            Integer expYear,
            @NotBlank @Size(min = 3, max = 4) String cvv,
            @Size(max = 120) String holderName,

            @NotNull @DecimalMin("1.00") @Digits(integer = 17, fraction = 2)
            BigDecimal amount,

            Boolean saveCard,
            @Size(max = 60) String nickname) {}

    public record Verify3dsRequest(@Size(max = 16) String otp, Boolean simulateDecline) {}
}
