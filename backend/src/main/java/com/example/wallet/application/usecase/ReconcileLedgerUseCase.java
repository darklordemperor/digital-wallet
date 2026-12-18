package com.example.wallet.application.usecase;

import com.example.wallet.application.port.out.ReconciliationRepository;
import com.example.wallet.application.port.out.WalletMetrics;
import com.example.wallet.domain.model.ReconciliationReport;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Detects wallets whose stored balance disagrees with their ledger. Read-only: it reports, it never repairs. */
@Service
public class ReconcileLedgerUseCase {

    static final int SAMPLE_LIMIT = 100;

    private static final Logger log = LoggerFactory.getLogger(ReconcileLedgerUseCase.class);

    private final ReconciliationRepository reconciliationRepository;
    private final WalletMetrics walletMetrics;
    private final Clock clock;

    public ReconcileLedgerUseCase(
            ReconciliationRepository reconciliationRepository, WalletMetrics walletMetrics, Clock clock) {
        this.reconciliationRepository = reconciliationRepository;
        this.walletMetrics = walletMetrics;
        this.clock = clock;
    }

    // REPEATABLE READ: the counts and the sample come from one snapshot, so they agree with each other.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReconciliationReport run() {
        Instant now = Instant.now(clock);
        long wallets = reconciliationRepository.countWallets();
        long mismatchCount = reconciliationRepository.countMismatches();
        List<ReconciliationReport.Mismatch> sample =
                mismatchCount == 0 ? List.of() : reconciliationRepository.findMismatches(SAMPLE_LIMIT);
        ReconciliationReport report = new ReconciliationReport(now, wallets, mismatchCount, sample);

        if (report.consistent()) {
            log.info("Ledger reconciliation OK: {} wallets checked", wallets);
        } else {
            // Wallet ids only: no names, emails or other personal data in logs.
            log.error(
                    "Ledger reconciliation found {} of {} wallets out of balance; first ids: {}",
                    mismatchCount,
                    wallets,
                    sample.stream().limit(10).map(m -> m.walletId().toString()).toList());
        }
        walletMetrics.reconciliationCompleted(mismatchCount, now);
        return report;
    }
}
