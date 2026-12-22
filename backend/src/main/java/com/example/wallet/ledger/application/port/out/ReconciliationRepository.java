package com.example.wallet.ledger.application.port.out;

import com.example.wallet.ledger.domain.model.ReconciliationReport;
import java.math.BigDecimal;
import java.util.List;

public interface ReconciliationRepository {

    long countWallets();

    long countMismatches();

    List<ReconciliationReport.Mismatch> findMismatches(int limit);

    /** Transfers without exactly one matching TRANSFER_OUT / TRANSFER_IN pair, plus orphan TRANSFER ledger rows. */
    long countUnbalancedTransfers();

    /**
     * Reversals without exactly one matching REVERSAL_OUT / REVERSAL_IN pair, orphan REVERSAL ledger rows, and
     * transfers whose {@code REVERSED} status disagrees with the existence of a reversal.
     */
    long countUnbalancedReversals();

    /** Top-ups without exactly one matching TOPUP credit, plus orphan TOPUP ledger rows. */
    long countUnmatchedTopups();

    BigDecimal sumWalletBalances();

    BigDecimal sumTopups();
}
