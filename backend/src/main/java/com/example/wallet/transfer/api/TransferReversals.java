package com.example.wallet.transfer.api;

import java.util.UUID;

/** Returns the money of a completed transfer on behalf of an admin. */
public interface TransferReversals {

    /** Repeating the same {@code idempotencyKey} returns the first reversal and moves nothing. */
    TransferReversal reverse(UUID adminUserId, UUID transferId, String reason, String idempotencyKey, String requestId);
}
