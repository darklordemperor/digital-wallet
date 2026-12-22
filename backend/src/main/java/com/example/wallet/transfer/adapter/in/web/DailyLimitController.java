package com.example.wallet.transfer.adapter.in.web;

import com.example.wallet.shared.domain.model.AuthenticatedUser;
import com.example.wallet.transfer.api.DailyLimitResponse;
import com.example.wallet.transfer.application.usecase.DailyLimitUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Transfer budget of the signed-in user's wallet. Keeps its original URL under wallets. */
@RestController
@RequestMapping("/api/v1/wallets")
@Tag(name = "Wallets", description = "Wallet balance and profile")
public class DailyLimitController {

    private final DailyLimitUseCase dailyLimitUseCase;

    public DailyLimitController(DailyLimitUseCase dailyLimitUseCase) {
        this.dailyLimitUseCase = dailyLimitUseCase;
    }

    @GetMapping("/me/daily-limit")
    @Operation(summary = "Today's outgoing transfer limit, amount used and remaining (Asia/Bangkok day)")
    public DailyLimitResponse getMyDailyLimit(@AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return DailyLimitResponse.from(dailyLimitUseCase.forUser(authenticatedUser.userId()));
    }
}
