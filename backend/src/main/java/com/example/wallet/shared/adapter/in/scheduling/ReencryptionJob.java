package com.example.wallet.shared.adapter.in.scheduling;

import com.example.wallet.shared.application.usecase.ReencryptUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Repeats, because an instance that still has the previous settings can write values with the previous key. */
@Component
public class ReencryptionJob {

    private final ReencryptUseCase reencryptUseCase;

    public ReencryptionJob(ReencryptUseCase reencryptUseCase) {
        this.reencryptUseCase = reencryptUseCase;
    }

    @Scheduled(fixedDelayString = "${wallet.reencryption.delay:PT5M}", initialDelayString = "PT20S")
    public void run() {
        reencryptUseCase.run();
    }
}
