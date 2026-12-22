package com.example.wallet.transfer.adapter.in.web;

import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import com.example.wallet.transfer.application.usecase.FavoritesUseCase;
import com.example.wallet.transfer.domain.model.FavoriteTransfer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/favorites")
@Tag(name = "Favorites", description = "Favorite transfers shown on the dashboard")
public class FavoriteController {

    private final FavoritesUseCase favoritesUseCase;

    public FavoriteController(FavoritesUseCase favoritesUseCase) {
        this.favoritesUseCase = favoritesUseCase;
    }

    @GetMapping
    @Operation(summary = "My favorite transfers, newest first (max 10)")
    public List<FavoriteResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return favoritesUseCase.list(user.userId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Save a transfer I sent as a favorite (recipient, amount and note)")
    public FavoriteResponse add(
            @AuthenticationPrincipal AuthenticatedUser user, @Valid @RequestBody AddFavoriteRequest request) {
        return toResponse(favoritesUseCase.addFromTransfer(user.userId(), request.transferId(), request.nickname()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a favorite")
    public void delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        favoritesUseCase.delete(user.userId(), id);
    }

    private FavoriteResponse toResponse(FavoriteTransfer f) {
        RecipientRef r = f.recipient();
        // The owner typed this value, so it is returned in full to pre-fill the Transfer form.
        return new FavoriteResponse(
                f.id(),
                f.nickname(),
                r.type(),
                r.bankCode(),
                r.value(),
                favoritesUseCase.display(r),
                f.recipientName(),
                f.amount(),
                f.note(),
                f.createdAt());
    }

    public record AddFavoriteRequest(
            @NotNull UUID transferId, @Size(max = 60) String nickname) {}

    public record FavoriteResponse(
            UUID id,
            String nickname,
            RecipientRef.Type recipientType,
            String bankCode,
            String recipientValue,
            String recipientDisplay,
            String recipientName,
            BigDecimal amount,
            String note,
            Instant createdAt) {}
}
