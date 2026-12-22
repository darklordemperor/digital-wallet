package com.example.wallet.ledger.application.port.out;

import com.example.wallet.ledger.domain.model.Wallet;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletRepository {

    Wallet insert(UUID userId);

    Optional<Wallet> findByUserId(UUID userId);

    Optional<Wallet> findByUserIdForUpdate(UUID userId);

    List<Wallet> findByIdsInOrderForUpdate(UUID firstWalletId, UUID secondWalletId);

    Wallet updateBalance(UUID walletId, BigDecimal newBalance);

    Optional<Wallet> findByIdForUpdate(UUID walletId);

    Wallet updateStatus(UUID walletId, String status);

    Optional<Wallet> findById(UUID walletId);

    Optional<BigDecimal> findDailyTransferLimit(UUID walletId);

    /** {@code null} clears the override so the application default applies. */
    void updateDailyTransferLimit(UUID walletId, BigDecimal dailyLimit);
}
