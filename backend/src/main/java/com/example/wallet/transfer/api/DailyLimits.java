package com.example.wallet.transfer.api;

import java.math.BigDecimal;
import java.util.UUID;

/** Changes a wallet's daily transfer limit on behalf of an admin. */
public interface DailyLimits {

    /** A null {@code newLimit} goes back to the application default. */
    DailyLimitStatus set(UUID adminUserId, UUID walletId, BigDecimal newLimit, String reason, String requestId);
}
