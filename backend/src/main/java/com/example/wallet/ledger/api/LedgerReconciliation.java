package com.example.wallet.ledger.api;

/** Compares every wallet balance with its ledger entries and checks the double-entry invariants. */
public interface LedgerReconciliation {

    ReconciliationReport run();
}
