package com.example.wallet.reporting.application.usecase;

import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.reporting.domain.model.MonthlySummary;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.Clock;
import java.time.YearMonth;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class MonthlySummaryUseCase {

    private final WalletAccounts walletAccounts;
    private final MonthlySummaryCache cache;
    private final Clock clock;

    public MonthlySummaryUseCase(WalletAccounts walletAccounts, MonthlySummaryCache cache, Clock clock) {
        this.walletAccounts = walletAccounts;
        this.cache = cache;
        this.clock = clock;
    }

    public MonthlySummary get(UUID userId, YearMonth month) {
        return cache.get(ownWalletId(userId), closed(month));
    }

    public MonthlySummary refresh(UUID userId, YearMonth month) {
        return cache.refresh(ownWalletId(userId), closed(month));
    }

    /** The wallet always comes from the authenticated user, never from the request, before any cache access. */
    private UUID ownWalletId(UUID userId) {
        return walletAccounts
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."))
                .id();
    }

    private BangkokMonth closed(YearMonth month) {
        BangkokMonth period = new BangkokMonth(month);
        if (!period.isClosed(clock)) {
            throw new InvalidInputException("Only closed months (before the current Bangkok month) are summarized");
        }
        return period;
    }
}
