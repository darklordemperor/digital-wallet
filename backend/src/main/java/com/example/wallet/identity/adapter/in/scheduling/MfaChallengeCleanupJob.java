package com.example.wallet.identity.adapter.in.scheduling;

import com.example.wallet.identity.application.usecase.PurgeMfaChallengesUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Nightly purge of expired login MFA challenges. */
@Component
@ConditionalOnProperty(name = "wallet.cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class MfaChallengeCleanupJob {

    private final PurgeMfaChallengesUseCase purgeMfaChallengesUseCase;

    public MfaChallengeCleanupJob(PurgeMfaChallengesUseCase purgeMfaChallengesUseCase) {
        this.purgeMfaChallengesUseCase = purgeMfaChallengesUseCase;
    }

    @Scheduled(cron = "${wallet.cleanup.cron:0 45 3 * * *}")
    public void run() {
        purgeMfaChallengesUseCase.run();
    }
}
