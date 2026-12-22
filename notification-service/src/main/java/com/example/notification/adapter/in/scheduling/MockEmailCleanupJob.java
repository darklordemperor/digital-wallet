package com.example.notification.adapter.in.scheduling;

import com.example.notification.application.PurgeMockEmailsUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Nightly purge of old mock emails. */
@Component
@ConditionalOnProperty(name = "notification.mock-email.cleanup-enabled", havingValue = "true", matchIfMissing = true)
public class MockEmailCleanupJob {

    private final PurgeMockEmailsUseCase purgeMockEmailsUseCase;

    public MockEmailCleanupJob(PurgeMockEmailsUseCase purgeMockEmailsUseCase) {
        this.purgeMockEmailsUseCase = purgeMockEmailsUseCase;
    }

    @Scheduled(cron = "${notification.mock-email.cleanup-cron:0 45 3 * * *}")
    public void run() {
        purgeMockEmailsUseCase.run();
    }
}
