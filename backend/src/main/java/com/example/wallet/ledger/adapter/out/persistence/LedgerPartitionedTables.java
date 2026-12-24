package com.example.wallet.ledger.adapter.out.persistence;

import com.example.wallet.shared.application.port.out.PartitionedTables;
import java.util.List;
import org.springframework.stereotype.Component;

/** This module's tables that are split by month. */
@Component
class LedgerPartitionedTables implements PartitionedTables {

    @Override
    public List<String> tables() {
        return List.of("ledger.ledger_entries");
    }
}
