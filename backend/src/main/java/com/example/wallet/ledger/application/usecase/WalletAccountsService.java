package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Opens the safe part of {@link WalletRepository} to other modules; {@code updateBalance} stays inside. */
@Service
public class WalletAccountsService implements WalletAccounts {

    private final WalletRepository walletRepository;

    public WalletAccountsService(WalletRepository walletRepository) {
        this.walletRepository = walletRepository;
    }

    @Override
    public Wallet open(UUID userId) {
        return walletRepository.insert(userId);
    }

    @Override
    public Optional<Wallet> findById(UUID walletId) {
        return walletRepository.findById(walletId);
    }

    @Override
    public Optional<Wallet> findByUserId(UUID userId) {
        return walletRepository.findByUserId(userId);
    }

    @Override
    public List<UUID> findIdsAfter(UUID afterId, int limit) {
        return walletRepository.findIdsAfter(afterId, limit);
    }

    @Override
    public Optional<Wallet> lock(UUID walletId) {
        return walletRepository.findByIdForUpdate(walletId);
    }

    @Override
    public Optional<Wallet> lockByUserId(UUID userId) {
        return walletRepository.findByUserIdForUpdate(userId);
    }

    @Override
    public List<Wallet> lockPair(UUID firstWalletId, UUID secondWalletId) {
        return walletRepository.findByIdsInOrderForUpdate(firstWalletId, secondWalletId);
    }

    @Override
    public Optional<BigDecimal> findDailyTransferLimit(UUID walletId) {
        return walletRepository.findDailyTransferLimit(walletId);
    }

    @Override
    public void updateDailyTransferLimit(UUID walletId, BigDecimal dailyLimit) {
        walletRepository.updateDailyTransferLimit(walletId, dailyLimit);
    }
}
