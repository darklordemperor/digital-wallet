package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.LedgerReconciliation;
import com.example.wallet.ledger.api.ReconciliationReport;
import com.example.wallet.ledger.application.port.out.ReconciliationRepository;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Detects wallets whose stored balance disagrees with their ledger and checks the system-wide double-entry
 * invariants. Read-only: it reports, it never repairs.
 */
@Service
public class ReconcileLedgerUseCase implements LedgerReconciliation {

    static final int SAMPLE_LIMIT = 100;
    public static final String TRANSFER_PAIRS = "TRANSFER_PAIRS";
    public static final String REVERSAL_PAIRS = "REVERSAL_PAIRS";
    public static final String TOPUP_CREDITS = "TOPUP_CREDITS";
    public static final String SYSTEM_TOTAL = "SYSTEM_TOTAL";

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

    @Override
    // REPEATABLE READ: the counts and the sample come from one snapshot, so they agree with each other.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReconciliationReport run() {
        Instant now = Instant.now(clock);
        long wallets = reconciliationRepository.countWallets();
        long mismatchCount = reconciliationRepository.countMismatches();
        List<ReconciliationReport.Mismatch> sample =
                mismatchCount == 0 ? List.of() : reconciliationRepository.findMismatches(SAMPLE_LIMIT);
        BigDecimal totalBalance = reconciliationRepository.sumWalletBalances();
        BigDecimal totalTopups = reconciliationRepository.sumTopups();
        List<ReconciliationReport.InvariantCheck> invariants = List.of(
                new ReconciliationReport.InvariantCheck(
                        TRANSFER_PAIRS,
                        "Each transfer has exactly one TRANSFER_OUT on the sender and one TRANSFER_IN on the"
                                + " recipient for the transfer amount",
                        reconciliationRepository.countUnbalancedTransfers()),
                new ReconciliationReport.InvariantCheck(
                        REVERSAL_PAIRS,
                        "Each reversal has exactly one REVERSAL_OUT on the original recipient and one REVERSAL_IN"
                                + " on the original sender, and only reversed transfers are marked REVERSED",
                        reconciliationRepository.countUnbalancedReversals()),
                new ReconciliationReport.InvariantCheck(
                        TOPUP_CREDITS,
                        "Each top-up has exactly one TOPUP credit on its wallet for the top-up amount",
                        reconciliationRepository.countUnmatchedTopups()),
                new ReconciliationReport.InvariantCheck(
                        SYSTEM_TOTAL,
                        "Sum of all wallet balances equals sum of all top-ups (money only enters via top-ups)",
                        totalBalance.compareTo(totalTopups) == 0 ? 0 : 1));
        ReconciliationReport report =
                new ReconciliationReport(now, wallets, mismatchCount, sample, invariants, totalBalance, totalTopups);

        if (report.consistent()) {
            log.info("Ledger reconciliation OK: {} wallets checked, all double-entry invariants hold", wallets);
        } else {
            if (mismatchCount > 0) {
                // Wallet ids only: no names, emails or other personal data in logs.
                log.error(
                        "Ledger reconciliation found {} of {} wallets out of balance; first ids: {}",
                        mismatchCount,
                        wallets,
                        sample.stream()
                                .limit(10)
                                .map(m -> m.walletId().toString())
                                .toList());
            }
            invariants.stream()
                    .filter(check -> !check.holds())
                    .forEach(check -> log.error(
                            "Double-entry invariant {} violated by {} record(s); total balance {} vs top-ups {}",
                            check.name(),
                            check.violations(),
                            totalBalance,
                            totalTopups));
        }
        walletMetrics.reconciliationCompleted(mismatchCount, report.invariantViolations(), now);
        return report;
    }
}
