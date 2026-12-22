package com.example.wallet.notification.application.usecase;

import com.example.wallet.notification.application.port.out.MockMailboxRepository;
import com.example.wallet.shared.application.usecase.BatchDelete;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Deletes mock emails older than the retention period. */
@Service
public class PurgeMockEmailsUseCase {

    private static final Logger log = LoggerFactory.getLogger(PurgeMockEmailsUseCase.class);

    private final MockMailboxRepository repository;
    private final Clock clock;
    private final Duration retention;

    public PurgeMockEmailsUseCase(
            MockMailboxRepository repository,
            Clock clock,
            @Value("${wallet.cleanup.mock-email-retention:P30D}") Duration retention) {
        if (retention.compareTo(Duration.ofDays(1)) < 0) {
            throw new IllegalStateException("wallet.cleanup.mock-email-retention must be at least 1 day");
        }
        this.repository = repository;
        this.clock = clock;
        this.retention = retention;
    }

    /** Returns the number of rows deleted. Not transactional: each batch commits on its own. */
    public int run() {
        int deleted = BatchDelete.run(Instant.now(clock).minus(retention), repository::deleteCreatedBefore);
        if (deleted > 0) {
            log.info("Purged {} mock emails", deleted);
        }
        return deleted;
    }
}
