package com.example.wallet.ledger.adapter.in.scheduling;

import com.example.wallet.ledger.application.usecase.ReconcileLedgerUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Periodic ledger-vs-balance check; results surface as metrics and an ERROR log line on mismatch. */
@Component
@ConditionalOnProperty(name = "wallet.reconciliation.enabled", havingValue = "true", matchIfMissing = true)
public class LedgerReconciliationJob {

    private final ReconcileLedgerUseCase reconcileLedgerUseCase;

    public LedgerReconciliationJob(ReconcileLedgerUseCase reconcileLedgerUseCase) {
        this.reconcileLedgerUseCase = reconcileLedgerUseCase;
    }

    @Scheduled(cron = "${wallet.reconciliation.cron:0 */15 * * * *}")
    public void run() {
        reconcileLedgerUseCase.run();
    }
}
