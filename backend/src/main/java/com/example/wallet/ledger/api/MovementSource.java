package com.example.wallet.ledger.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Implemented by a module that moves money, once per kind of movement, so the ledger can check its entries against the
 * module's own records without reading that module's tables. The order of the beans is the order in the report.
 */
public interface MovementSource {

    /** Stable name of the check in the reconciliation report, e.g. {@code TRANSFER_PAIRS}. */
    String checkName();

    String description();

    /** The {@code reference_type} of the ledger entries these movements produced. */
    String referenceType();

    /** Movements in id order, after {@code afterId}; null starts from the first one. */
    List<Movement> findAfter(UUID afterId, int limit);

    /** Records that disagree with each other inside the module, on top of what the ledger compares. */
    default long countOwnViolations() {
        return 0;
    }

    /**
     * @param debitWalletId null when the money comes from outside the system, as for a top-up
     * @param creditWalletId null when it leaves the system, as for a transfer to another bank
     */
    record Movement(UUID id, BigDecimal amount, UUID debitWalletId, UUID creditWalletId) {}
}
