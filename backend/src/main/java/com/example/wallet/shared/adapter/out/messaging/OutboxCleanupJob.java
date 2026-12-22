package com.example.wallet.shared.adapter.out.messaging;

import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Removes outbox rows that were already published to Kafka and are older than the retention window. */
@Component
public class OutboxCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(OutboxCleanupJob.class);
    private static final int BATCH_SIZE = 1000;

    private final OutboxEventRepository outboxEventRepository;
    private final Clock clock;
    private final Duration retention;

    public OutboxCleanupJob(
            OutboxEventRepository outboxEventRepository,
            Clock clock,
            @Value("${wallet.outbox.retention-days:7}") long retentionDays) {
        if (retentionDays < 1) {
            throw new IllegalStateException("wallet.outbox.retention-days must be at least 1");
        }
        this.outboxEventRepository = outboxEventRepository;
        this.clock = clock;
        this.retention = Duration.ofDays(retentionDays);
    }

    @Scheduled(cron = "${wallet.outbox.cleanup-cron:0 30 3 * * *}")
    public int cleanUp() {
        Instant cutoff = Instant.now(clock).minus(retention);
        int total = 0;
        int deleted;
        // Small batches keep each DELETE short so it never blocks the publisher for long.
        do {
            deleted = outboxEventRepository.deletePublishedBefore(cutoff, BATCH_SIZE);
            total += deleted;
        } while (deleted == BATCH_SIZE);
        if (total > 0) {
            log.info("Deleted {} published outbox events older than {}", total, cutoff);
        }
        return total;
    }
}
