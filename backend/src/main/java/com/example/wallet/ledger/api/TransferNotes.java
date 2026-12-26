package com.example.wallet.ledger.api;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Implemented by each module that owns transfers, so the history can show their notes. */
public interface TransferNotes {

    /** Which {@code reference_type} of ledger entries it knows. */
    Set<String> referenceTypes();

    /** Notes by transfer id; unknown ids are left out. */
    Map<UUID, TransferNote> findNotes(Collection<UUID> transferIds);

    /** @param recipientDisplay masked alias the sender used; null when the transfer was addressed by email */
    record TransferNote(String note, String recipientDisplay) {}
}
