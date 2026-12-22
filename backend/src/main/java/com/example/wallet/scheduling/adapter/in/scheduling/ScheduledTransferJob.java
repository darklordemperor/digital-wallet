package com.example.wallet.scheduling.adapter.in.scheduling;

import com.example.wallet.scheduling.application.usecase.RunDueScheduledTransfersUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Polls for due scheduled transfers. Safe to run on several instances (rows are claimed with SKIP LOCKED). */
@Component
@ConditionalOnProperty(name = "wallet.scheduled-transfers.enabled", havingValue = "true", matchIfMissing = true)
public class ScheduledTransferJob {

    private final RunDueScheduledTransfersUseCase runDueScheduledTransfersUseCase;

    public ScheduledTransferJob(RunDueScheduledTransfersUseCase runDueScheduledTransfersUseCase) {
        this.runDueScheduledTransfersUseCase = runDueScheduledTransfersUseCase;
    }

    @Scheduled(fixedDelayString = "${wallet.scheduled-transfers.poll-delay-ms:30000}")
    public void run() {
        runDueScheduledTransfersUseCase.runDue();
    }
}
