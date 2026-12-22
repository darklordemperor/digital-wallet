package com.example.wallet.adapter.in.scheduling;

import com.example.wallet.application.usecase.PurgeExpiredDataUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Nightly purge of expired OTP / MFA challenges and old mock emails. */
@Component
@ConditionalOnProperty(name = "wallet.cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class ExpiredDataCleanupJob {

    private final PurgeExpiredDataUseCase purgeExpiredDataUseCase;

    public ExpiredDataCleanupJob(PurgeExpiredDataUseCase purgeExpiredDataUseCase) {
        this.purgeExpiredDataUseCase = purgeExpiredDataUseCase;
    }

    @Scheduled(cron = "${wallet.cleanup.cron:0 45 3 * * *}")
    public void run() {
        purgeExpiredDataUseCase.run();
    }
}
