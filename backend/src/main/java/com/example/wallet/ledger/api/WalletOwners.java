package com.example.wallet.ledger.api;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Implemented by the module that knows the users, so the history can name the other party. */
public interface WalletOwners {

    /** Owners by user id; unknown ids are left out. */
    Map<UUID, WalletOwner> findOwners(Collection<UUID> userIds);

    record WalletOwner(String email, String fullName) {}
}
