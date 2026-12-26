package com.example.wallet.transfer.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Implemented by a module that sends money out of wallets in another way, so that the daily limit covers it too. */
public interface OtherOutgoing {

    /** What left the wallet since then and has not come back. */
    BigDecimal sumSince(UUID walletId, Instant since);
}
