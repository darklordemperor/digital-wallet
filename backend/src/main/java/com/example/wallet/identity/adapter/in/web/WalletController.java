package com.example.wallet.identity.adapter.in.web;

import com.example.wallet.identity.application.usecase.GetMyWalletUseCase;
import com.example.wallet.identity.application.usecase.MyWalletResult;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/wallets")
@Tag(name = "Wallets", description = "Wallet balance and profile")
public class WalletController {

    private final GetMyWalletUseCase getMyWalletUseCase;

    public WalletController(GetMyWalletUseCase getMyWalletUseCase) {
        this.getMyWalletUseCase = getMyWalletUseCase;
    }

    @GetMapping("/me")
    @Operation(summary = "Get the authenticated user's wallet summary")
    public WalletMeResponse getMyWallet(@AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        MyWalletResult result = getMyWalletUseCase.execute(authenticatedUser.userId());
        return new WalletMeResponse(
                result.wallet().id(),
                result.user().email(),
                result.user().fullName(),
                result.wallet().balance(),
                result.wallet().currency(),
                result.wallet().status(),
                result.wallet().updatedAt());
    }

    public record WalletMeResponse(
            UUID walletId,
            String email,
            String fullName,
            BigDecimal balance,
            String currency,
            String status,
            Instant updatedAt) {}
}
