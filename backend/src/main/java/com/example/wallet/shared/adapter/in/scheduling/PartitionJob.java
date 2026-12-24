package com.example.wallet.shared.adapter.in.scheduling;

import com.example.wallet.shared.application.usecase.MaintainPartitionsUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PartitionJob {

    private final MaintainPartitionsUseCase maintainPartitions;

    public PartitionJob(MaintainPartitionsUseCase maintainPartitions) {
        this.maintainPartitions = maintainPartitions;
    }

    @Scheduled(fixedDelayString = "${wallet.partitions.delay:PT12H}", initialDelayString = "PT15S")
    public void run() {
        maintainPartitions.run();
    }
}
