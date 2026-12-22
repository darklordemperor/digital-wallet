package com.example.wallet.ledger.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Finds, opens and locks wallets. It cannot change a balance: that is {@link LedgerPosting}. The {@code lock} methods
 * hold the row until the caller's transaction ends.
 */
public interface WalletAccounts {

    /** Opens an empty wallet for a new user. */
    Wallet open(UUID userId);

    Optional<Wallet> findById(UUID walletId);

    Optional<Wallet> findByUserId(UUID userId);

    /** Wallet ids in ascending order, after {@code afterId}; null starts from the first one. */
    List<UUID> findIdsAfter(UUID afterId, int limit);

    Optional<Wallet> lock(UUID walletId);

    Optional<Wallet> lockByUserId(UUID userId);

    /** Locks both wallets in ascending id order, so two callers with the same pair cannot deadlock. */
    List<Wallet> lockPair(UUID firstWalletId, UUID secondWalletId);

    /** The wallet's own daily limit; empty when the application default applies. */
    Optional<BigDecimal> findDailyTransferLimit(UUID walletId);

    /** {@code null} clears the override so the application default applies. */
    void updateDailyTransferLimit(UUID walletId, BigDecimal dailyLimit);
}
