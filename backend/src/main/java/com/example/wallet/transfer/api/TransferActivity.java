package com.example.wallet.transfer.api;

import java.time.Instant;
import java.util.UUID;

/** How often a wallet sends money. */
public interface TransferActivity {

    /** Transfers the wallet sent in {@code [from, to]}, both inclusive. */
    long countSentBetween(UUID fromWalletId, Instant from, Instant to);
}
