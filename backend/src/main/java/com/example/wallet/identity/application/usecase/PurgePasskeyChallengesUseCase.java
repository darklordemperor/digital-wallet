package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.PasskeyRepository;
import com.example.wallet.shared.application.usecase.BatchDelete;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Deletes challenges that no device answered. Answered ones are gone already. */
@Service
public class PurgePasskeyChallengesUseCase {

    private static final Logger log = LoggerFactory.getLogger(PurgePasskeyChallengesUseCase.class);

    private final PasskeyRepository repository;
    private final Clock clock;

    public PurgePasskeyChallengesUseCase(PasskeyRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Returns the number of rows deleted. Not transactional: each batch commits on its own. */
    public int run() {
        int deleted = BatchDelete.run(Instant.now(clock), repository::deleteChallengesExpiredBefore);
        if (deleted > 0) {
            log.info("Purged {} passkey challenges", deleted);
        }
        return deleted;
    }
}
