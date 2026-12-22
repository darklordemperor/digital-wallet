package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.LedgerReconciliation;
import com.example.wallet.ledger.api.MovementSource;
import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.ReconciliationReport;
import com.example.wallet.ledger.application.port.out.ReconciliationRepository;
import com.example.wallet.ledger.application.port.out.ReconciliationRepository.MovementCheck;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
    private static final int PAGE_SIZE = 1_000;
    public static final String SYSTEM_TOTAL = "SYSTEM_TOTAL";

    private static final Logger log = LoggerFactory.getLogger(ReconcileLedgerUseCase.class);

    private final ReconciliationRepository reconciliationRepository;
    private final List<MovementSource> movementSources;
    private final WalletMetrics walletMetrics;
    private final Clock clock;

    public ReconcileLedgerUseCase(
            ReconciliationRepository reconciliationRepository,
            List<MovementSource> movementSources,
            WalletMetrics walletMetrics,
            Clock clock) {
        this.reconciliationRepository = reconciliationRepository;
        this.movementSources = List.copyOf(movementSources);
        this.walletMetrics = walletMetrics;
        this.clock = clock;
    }

    @Override
    // REPEATABLE READ: every count, page and sample comes from one snapshot, so they agree with each other.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReconciliationReport run() {
        Instant now = Instant.now(clock);
        long wallets = reconciliationRepository.countWallets();
        long mismatchCount = reconciliationRepository.countMismatches();
        List<ReconciliationReport.Mismatch> sample =
                mismatchCount == 0 ? List.of() : reconciliationRepository.findMismatches(SAMPLE_LIMIT);
        BigDecimal totalBalance = reconciliationRepository.sumWalletBalances();
        BigDecimal totalTopups = BigDecimal.ZERO.setScale(2);
        List<ReconciliationReport.InvariantCheck> invariants = new ArrayList<>();
        for (MovementSource source : movementSources) {
            SourceResult result = check(source);
            totalTopups = totalTopups.add(result.enteredTotal());
            invariants.add(new ReconciliationReport.InvariantCheck(
                    source.checkName(), source.description(), result.violations()));
        }
        invariants.add(new ReconciliationReport.InvariantCheck(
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
            report.invariants().stream()
                    .filter(check -> !check.holds())
                    .forEach(check -> log.error(
                            "Double-entry invariant {} violated by {} record(s); total balance {} vs top-ups {}",
                            check.name(),
                            check.violations(),
                            report.totalWalletBalance(),
                            report.totalTopups()));
        }
        walletMetrics.reconciliationCompleted(mismatchCount, report.invariantViolations(), now);
        return report;
    }

    /** Finds movements the ledger recorded wrongly or not at all, and ledger entries that belong to no movement. */
    private SourceResult check(MovementSource source) {
        long recorded = 0;
        long violations = source.countOwnViolations();
        BigDecimal enteredTotal = BigDecimal.ZERO;
        UUID lastId = null;
        List<Movement> page;
        do {
            page = source.findAfter(lastId, PAGE_SIZE);
            if (page.isEmpty()) {
                break;
            }
            MovementCheck result = reconciliationRepository.check(source.referenceType(), page);
            recorded += result.recorded();
            violations += result.unbalanced();
            enteredTotal = page.stream()
                    .filter(movement -> movement.debitWalletId() == null)
                    .map(Movement::amount)
                    .reduce(enteredTotal, BigDecimal::add);
            lastId = page.getLast().id();
        } while (page.size() == PAGE_SIZE);
        long orphans = reconciliationRepository.countReferences(source.referenceType()) - recorded;
        return new SourceResult(violations + orphans, enteredTotal);
    }

    private record SourceResult(long violations, BigDecimal enteredTotal) {}
}
