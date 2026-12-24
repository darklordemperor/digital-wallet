package com.example.wallet.shared.application.port.out;

import java.time.YearMonth;

public interface PartitionRepository {

    /** Creates the missing monthly partitions, both months included. Returns how many. */
    int addMonths(String table, YearMonth first, YearMonth last);

    /** Rows that fit into no month. */
    long countUnpartitioned(String table);
}
