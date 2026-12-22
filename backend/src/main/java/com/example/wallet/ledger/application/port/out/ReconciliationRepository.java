package com.example.wallet.ledger.application.port.out;

import com.example.wallet.ledger.api.MovementSource.Movement;
import com.example.wallet.ledger.api.ReconciliationReport;
import java.math.BigDecimal;
import java.util.List;

public interface ReconciliationRepository {

    long countWallets();

    long countMismatches();

    List<ReconciliationReport.Mismatch> findMismatches(int limit);

    /** Compares movements with their ledger entries. */
    MovementCheck check(String referenceType, List<Movement> movements);

    /** How many different movements of this type the ledger has entries for. */
    long countReferences(String referenceType);

    BigDecimal sumWalletBalances();

    /**
     * @param recorded movements that have at least one ledger entry
     * @param unbalanced movements without exactly the expected debit and credit
     */
    record MovementCheck(long recorded, long unbalanced) {}
}
