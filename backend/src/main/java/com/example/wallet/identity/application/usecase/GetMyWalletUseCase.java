package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetMyWalletUseCase {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;

    public GetMyWalletUseCase(UserRepository userRepository, WalletRepository walletRepository) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
    }

    @Transactional(readOnly = true)
    public MyWalletResult execute(UUID userId) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        Wallet wallet = walletRepository
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        return new MyWalletResult(user, wallet);
    }
}
