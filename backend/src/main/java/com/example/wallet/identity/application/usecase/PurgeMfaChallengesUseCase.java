package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.MfaRepository;
import com.example.wallet.shared.application.usecase.BatchDelete;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Deletes expired login MFA challenges. A grace period keeps recent ones for support / debugging. */
@Service
public class PurgeMfaChallengesUseCase {

    private static final Logger log = LoggerFactory.getLogger(PurgeMfaChallengesUseCase.class);

    private final MfaRepository repository;
    private final Clock clock;
    private final Duration grace;

    public PurgeMfaChallengesUseCase(
            MfaRepository repository, Clock clock, @Value("${wallet.cleanup.challenge-grace:PT24H}") Duration grace) {
        if (grace.isNegative()) {
            throw new IllegalStateException("wallet.cleanup.challenge-grace must not be negative");
        }
        this.repository = repository;
        this.clock = clock;
        this.grace = grace;
    }

    /** Returns the number of rows deleted. Not transactional: each batch commits on its own. */
    public int run() {
        int deleted = BatchDelete.run(Instant.now(clock).minus(grace), repository::deleteChallengesExpiredBefore);
        if (deleted > 0) {
            log.info("Purged {} login MFA challenges", deleted);
        }
        return deleted;
    }
}
