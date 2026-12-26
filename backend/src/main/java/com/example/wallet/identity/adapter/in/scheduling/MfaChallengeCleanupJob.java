package com.example.wallet.identity.adapter.in.scheduling;

import com.example.wallet.identity.application.usecase.PurgeMfaChallengesUseCase;
import com.example.wallet.identity.application.usecase.PurgePasskeyChallengesUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Nightly purge of expired challenges of the sign-in: 2FA codes and passkeys. */
@Component
@ConditionalOnProperty(name = "wallet.cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class MfaChallengeCleanupJob {

    private final PurgeMfaChallengesUseCase purgeMfaChallengesUseCase;
    private final PurgePasskeyChallengesUseCase purgePasskeyChallengesUseCase;

    public MfaChallengeCleanupJob(
            PurgeMfaChallengesUseCase purgeMfaChallengesUseCase,
            PurgePasskeyChallengesUseCase purgePasskeyChallengesUseCase) {
        this.purgePasskeyChallengesUseCase = purgePasskeyChallengesUseCase;
        this.purgeMfaChallengesUseCase = purgeMfaChallengesUseCase;
    }

    @Scheduled(cron = "${wallet.cleanup.cron:0 45 3 * * *}")
    public void run() {
        purgeMfaChallengesUseCase.run();
        purgePasskeyChallengesUseCase.run();
    }
}
