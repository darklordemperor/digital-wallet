package com.example.wallet.reporting.api;

/** Clears the cached monthly summaries. */
public interface MonthlySummaryEviction {

    /** Name of the cache, for the cache manager in {@code config}. */
    String CACHE = "monthlySummary";

    /**
     * Drops every cached summary. Closed months never change in an append-only ledger (corrections are new
     * entries in the current month), so this is only needed after operations outside the app, such as a
     * database restore.
     */
    void evictAll();
}
