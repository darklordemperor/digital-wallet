package com.example.wallet.notification.adapter.in.scheduling;

import com.example.wallet.notification.application.usecase.PurgeMockEmailsUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Nightly purge of old mock emails. */
@Component
@ConditionalOnProperty(name = "wallet.cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class MockEmailCleanupJob {

    private final PurgeMockEmailsUseCase purgeMockEmailsUseCase;

    public MockEmailCleanupJob(PurgeMockEmailsUseCase purgeMockEmailsUseCase) {
        this.purgeMockEmailsUseCase = purgeMockEmailsUseCase;
    }

    @Scheduled(cron = "${wallet.cleanup.cron:0 45 3 * * *}")
    public void run() {
        purgeMockEmailsUseCase.run();
    }
}
