package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetMyWalletUseCase {

    private final UserRepository userRepository;
    private final WalletAccounts walletAccounts;

    public GetMyWalletUseCase(UserRepository userRepository, WalletAccounts walletAccounts) {
        this.userRepository = userRepository;
        this.walletAccounts = walletAccounts;
    }

    @Transactional(readOnly = true)
    public MyWalletResult execute(UUID userId) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        Wallet wallet = walletAccounts
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        return new MyWalletResult(user, wallet);
    }
}
