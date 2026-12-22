package com.example.wallet.ledger.domain.model;

import java.util.UUID;

/** @param counterpartyUserId owner of the other wallet; null for a top-up */
public record HistoryEntry(LedgerEntry entry, UUID counterpartyUserId) {}
