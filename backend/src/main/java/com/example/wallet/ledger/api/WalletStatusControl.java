package com.example.wallet.ledger.api;

import java.util.UUID;

/** Freezes and unfreezes wallets on behalf of an admin. */
public interface WalletStatusControl {

    /** Idempotent: asking for the current status changes nothing and writes no audit row. */
    Wallet changeStatus(UUID adminUserId, UUID walletId, String status, String reason, String requestId);
}
