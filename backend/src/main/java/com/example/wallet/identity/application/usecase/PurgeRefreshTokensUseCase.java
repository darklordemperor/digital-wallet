package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.RefreshTokenRepository;
import com.example.wallet.shared.application.usecase.BatchDelete;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Deletes refresh tokens some time after they expired. Until then a rotated one has to stay: it is how a stolen token
 * is recognized.
 */
@Service
public class PurgeRefreshTokensUseCase {

    private static final Logger log = LoggerFactory.getLogger(PurgeRefreshTokensUseCase.class);

    private final RefreshTokenRepository repository;
    private final Clock clock;
    private final Duration grace;

    public PurgeRefreshTokensUseCase(
            RefreshTokenRepository repository,
            Clock clock,
            @Value("${wallet.cleanup.challenge-grace:PT24H}") Duration grace) {
        this.repository = repository;
        this.clock = clock;
        this.grace = grace;
    }

    /** Returns the number of rows deleted. Not transactional: each batch commits on its own. */
    public int run() {
        int deleted = BatchDelete.run(Instant.now(clock).minus(grace), repository::deleteExpiredBefore);
        if (deleted > 0) {
            log.info("Purged {} refresh tokens", deleted);
        }
        return deleted;
    }
}
