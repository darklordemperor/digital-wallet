package com.example.wallet.shared.application.port.out;

import java.util.List;

/** Implemented by each module that has tables split by month. Names from the code, never from input. */
public interface PartitionedTables {

    /** With the schema, for example {@code ledger.ledger_entries}. */
    List<String> tables();
}
