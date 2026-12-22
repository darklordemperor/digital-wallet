package com.example.wallet.transfer.adapter.in.scheduling;

import com.example.wallet.transfer.application.usecase.PurgeTransferOtpUseCase;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Nightly purge of expired transfer OTP challenges. */
@Component
@ConditionalOnProperty(name = "wallet.cleanup.enabled", havingValue = "true", matchIfMissing = true)
public class TransferOtpCleanupJob {

    private final PurgeTransferOtpUseCase purgeTransferOtpUseCase;

    public TransferOtpCleanupJob(PurgeTransferOtpUseCase purgeTransferOtpUseCase) {
        this.purgeTransferOtpUseCase = purgeTransferOtpUseCase;
    }

    @Scheduled(cron = "${wallet.cleanup.cron:0 45 3 * * *}")
    public void run() {
        purgeTransferOtpUseCase.run();
    }
}
