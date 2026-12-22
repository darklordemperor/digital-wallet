package com.example.wallet.shared.application.usecase;

import java.time.Instant;

/** One bounded delete of old rows: removes at most {@code limit} rows older than {@code cutoff}. */
@FunctionalInterface
public interface BatchDelete {

    int BATCH_SIZE = 1000;

    int apply(Instant cutoff, int limit);

    /**
     * Repeats {@code delete} until a batch is not full and returns the rows removed. Call it without a surrounding
     * transaction, so each batch commits on its own and a long purge never holds locks for long.
     */
    static int run(Instant cutoff, BatchDelete delete) {
        int total = 0;
        int deleted;
        do {
            deleted = delete.apply(cutoff, BATCH_SIZE);
            total += deleted;
        } while (deleted == BATCH_SIZE);
        return total;
    }
}
