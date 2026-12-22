package com.example.wallet.recipient.adapter.in.web;

import com.example.wallet.recipient.api.RecipientInput;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.recipient.application.usecase.RecipientsUseCase;
import com.example.wallet.recipient.domain.model.RecipientPreview;
import com.example.wallet.recipient.domain.model.SavedRecipient;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/recipients")
@Tag(name = "Recipients", description = "Recipient lookup and saved recipients")
public class RecipientController {

    private final RecipientsUseCase recipientsUseCase;

    public RecipientController(RecipientsUseCase recipientsUseCase) {
        this.recipientsUseCase = recipientsUseCase;
    }

    // POST, not GET: phone and account numbers must not end up in URLs or access logs.
    @PostMapping("/lookup")
    @Operation(summary = "Show the masked name of the owner of a PromptPay phone or bank account")
    public RecipientPreview lookup(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody RecipientInput request) {
        return recipientsUseCase.lookup(user.userId(), request.type(), request.bankCode(), request.value());
    }

    @GetMapping("/saved")
    @Operation(
            summary = "List saved recipients, newest first; with q / bankCode / limit: search them (autocomplete)",
            description = "Without parameters the full list is returned as before. q matches the nickname "
                    + "(case-insensitive) or digits of the number; results are always the caller's own entries.")
    public List<SavedRecipientResponse> listSaved(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String bankCode,
            @RequestParam(required = false) Integer limit) {
        List<SavedRecipient> found = q == null && bankCode == null && limit == null
                ? recipientsUseCase.listSaved(user.userId())
                : recipientsUseCase.searchSaved(user.userId(), q, bankCode, limit == null ? 8 : limit);
        return found.stream().map(this::toResponse).toList();
    }

    @PostMapping("/saved")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Save a recipient (saving the same alias again renames it)")
    public SavedRecipientResponse save(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody SaveRecipientRequest request) {
        SavedRecipient saved = recipientsUseCase.save(
                user.userId(),
                request.recipient().type(),
                request.recipient().bankCode(),
                request.recipient().value(),
                request.nickname());
        return toResponse(saved);
    }

    @DeleteMapping("/saved/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete a saved recipient")
    public void deleteSaved(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        recipientsUseCase.deleteSaved(user.userId(), id);
    }

    private SavedRecipientResponse toResponse(SavedRecipient saved) {
        RecipientRef ref = saved.ref();
        // The owner typed this number, so it is returned in full for re-use; display is the masked label.
        return new SavedRecipientResponse(
                saved.id(),
                saved.nickname(),
                ref.type(),
                ref.bankCode(),
                ref.value(),
                recipientsUseCase.display(ref),
                saved.createdAt());
    }

    public record SaveRecipientRequest(
            @NotNull @Valid RecipientInput recipient,
            @NotBlank @Size(max = 60) String nickname) {}

    public record SavedRecipientResponse(
            UUID id,
            String nickname,
            RecipientRef.Type type,
            String bankCode,
            String value,
            String display,
            Instant createdAt) {}
}
