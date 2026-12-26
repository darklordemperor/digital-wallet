package com.example.wallet.identity.adapter.in.scheduling;

import com.example.wallet.identity.application.usecase.PurgeRefreshTokensUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Nightly purge of expired refresh tokens. */
@Component
@ConditionalOnProperty(name = "wallet.cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class RefreshTokenCleanupJob {

    private final PurgeRefreshTokensUseCase purgeRefreshTokensUseCase;

    public RefreshTokenCleanupJob(PurgeRefreshTokensUseCase purgeRefreshTokensUseCase) {
        this.purgeRefreshTokensUseCase = purgeRefreshTokensUseCase;
    }

    @Scheduled(cron = "${wallet.cleanup.cron:0 45 3 * * *}")
    public void run() {
        purgeRefreshTokensUseCase.run();
    }
}
