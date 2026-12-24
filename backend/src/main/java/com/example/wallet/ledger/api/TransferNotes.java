package com.example.wallet.ledger.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Implemented by the module that owns transfers, so the history can show their notes. */
public interface TransferNotes {

    /** Notes by transfer id; unknown ids are left out. */
    Map<UUID, TransferNote> findNotes(Collection<UUID> transferIds);

    /** @param recipientDisplay masked alias the sender used; null when the transfer was addressed by email */
    record TransferNote(String note, String recipientDisplay) {}
}
