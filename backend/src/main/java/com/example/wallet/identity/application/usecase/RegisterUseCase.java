package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.PasswordHasher;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.EmailAlreadyExistsException;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegisterUseCase {

    private final UserRepository userRepository;
    private final WalletAccounts walletAccounts;
    private final AuditTrail auditTrail;
    private final PasswordHasher passwordHasher;
    private final SessionStarter sessionStarter;
    private final VerifyEmailUseCase verifyEmailUseCase;

    public RegisterUseCase(
            UserRepository userRepository,
            WalletAccounts walletAccounts,
            AuditTrail auditTrail,
            PasswordHasher passwordHasher,
            SessionStarter sessionStarter,
            VerifyEmailUseCase verifyEmailUseCase) {
        this.verifyEmailUseCase = verifyEmailUseCase;
        this.userRepository = userRepository;
        this.walletAccounts = walletAccounts;
        this.auditTrail = auditTrail;
        this.passwordHasher = passwordHasher;
        this.sessionStarter = sessionStarter;
    }

    @Transactional
    public AuthResult execute(String email, String rawPassword, String fullName, String userAgent, String requestId) {
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new EmailAlreadyExistsException(normalizedEmail);
        }

        String passwordHash = passwordHasher.hash(rawPassword);
        User user = userRepository.insert(normalizedEmail, passwordHash, fullName.trim());
        Wallet wallet = walletAccounts.open(user.id());

        String metadataJson = "{\"walletId\":\"" + wallet.id() + "\"}";
        auditTrail.record(new AuditLog(user.id(), "USER_REGISTERED", "USER", user.id(), requestId, metadataJson));

        verifyEmailUseCase.sendLink(user.id());
        return sessionStarter.start(user, userAgent);
    }
}
