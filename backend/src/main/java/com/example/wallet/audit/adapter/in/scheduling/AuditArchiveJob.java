package com.example.wallet.audit.adapter.in.scheduling;

import com.example.wallet.audit.application.usecase.AuditArchiveUseCase;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Two instances at the same time do no harm: they upload the same file under the same name, and only one of them finds
 * the partition to drop.
 */
@Component
@ConditionalOnProperty(name = "wallet.audit-archive.enabled", havingValue = "true")
public class AuditArchiveJob {

    private static final Logger log = LoggerFactory.getLogger(AuditArchiveJob.class);

    private final AuditArchiveUseCase auditArchive;

    public AuditArchiveJob(AuditArchiveUseCase auditArchive) {
        this.auditArchive = auditArchive;
    }

    @Scheduled(cron = "${wallet.audit-archive.cron:0 30 4 * * *}")
    public void run() {
        try {
            auditArchive.run();
        } catch (IOException | RuntimeException ex) {
            // The month is still in the database. Tomorrow is early enough.
            log.error("An old month of the audit log was not archived", ex);
        }
    }
}
