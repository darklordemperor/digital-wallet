package com.example.wallet.audit.adapter.in.scheduling;

import com.example.wallet.audit.application.usecase.AuditChainUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Seals new audit rows every few seconds and re-verifies the whole chain hourly. */
@Component
@ConditionalOnProperty(name = "wallet.audit-chain.enabled", havingValue = "true", matchIfMissing = true)
public class AuditChainJob {

    private static final int MAX_ROWS_PER_RUN = 5_000;

    private final AuditChainUseCase auditChainUseCase;

    public AuditChainJob(AuditChainUseCase auditChainUseCase) {
        this.auditChainUseCase = auditChainUseCase;
    }

    @Scheduled(fixedDelayString = "${wallet.audit-chain.seal-interval:PT10S}", initialDelayString = "PT15S")
    public void seal() {
        auditChainUseCase.sealPending(MAX_ROWS_PER_RUN);
    }

    @Scheduled(cron = "${wallet.audit-chain.verify-cron:0 7 * * * *}")
    public void verify() {
        auditChainUseCase.verify();
    }
}
