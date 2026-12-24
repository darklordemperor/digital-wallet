package com.example.wallet.shared.application.usecase;

import com.example.wallet.shared.application.port.out.PartitionRepository;
import com.example.wallet.shared.application.port.out.PartitionedTables;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Creates the partitions of the coming months ahead of time. Without one, rows would go into the default partition:
 * nothing is lost, but that month can then only be created after moving them.
 */
@Service
public class MaintainPartitionsUseCase {

    static final int MONTHS_AHEAD = 3;

    private static final Logger log = LoggerFactory.getLogger(MaintainPartitionsUseCase.class);

    private final List<PartitionedTables> modules;
    private final PartitionRepository repository;
    private final WalletMetrics walletMetrics;
    private final Clock clock;

    public MaintainPartitionsUseCase(
            List<PartitionedTables> modules, PartitionRepository repository, WalletMetrics walletMetrics, Clock clock) {
        this.modules = modules;
        this.repository = repository;
        this.walletMetrics = walletMetrics;
        this.clock = clock;
    }

    public void run() {
        YearMonth now = YearMonth.now(clock.withZone(ZoneOffset.UTC));
        for (PartitionedTables module : modules) {
            for (String table : module.tables()) {
                int created = repository.addMonths(table, now, now.plusMonths(MONTHS_AHEAD));
                if (created > 0) {
                    log.info("Created {} monthly partitions of {}", created, table);
                }
                walletMetrics.partitionsMaintained(table, repository.countUnpartitioned(table), clock.instant());
            }
        }
    }
}
