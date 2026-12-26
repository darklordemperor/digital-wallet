package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.PasskeyRepository;
import com.example.wallet.identity.application.port.out.PasskeyVerifier;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.PasskeyRejectedException;
import com.example.wallet.identity.domain.model.User;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Signs in with a passkey. No code of an authenticator app is asked for, because the device was unlocked by its user:
 * that is a second factor already. The lock after wrong passwords does not count here either. A passkey cannot be
 * guessed, and nobody should be able to lock the owner out by typing nonsense.
 */
@Service
public class PasskeyLoginUseCase {

    private final PasskeyRepository repository;
    private final PasskeyChallenges challenges;
    private final PasskeyVerifier verifier;
    private final UserRepository userRepository;
    private final SessionStarter sessionStarter;
    private final Clock clock;

    public PasskeyLoginUseCase(
            PasskeyRepository repository,
            PasskeyChallenges challenges,
            PasskeyVerifier verifier,
            UserRepository userRepository,
            SessionStarter sessionStarter,
            Clock clock) {
        this.repository = repository;
        this.challenges = challenges;
        this.verifier = verifier;
        this.userRepository = userRepository;
        this.sessionStarter = sessionStarter;
        this.clock = clock;
    }

    /** Names no accounts and no passkeys. The device knows which ones it has for this site. */
    @Transactional
    public PasskeyOptions.Request start() {
        return new PasskeyOptions.Request(
                challenges.create(null), PasskeyChallenges.VALIDITY.toMillis(), verifier.domain(), "required");
    }

    // noRollbackFor: a challenge is used up by a wrong answer too.
    @Transactional(noRollbackFor = PasskeyRejectedException.class)
    public AuthResult finish(String credentialJson, String userAgent) {
        PasskeyVerifier.Use use = verifier.verifyUse(
                credentialJson, challenge -> challenges.redeem(challenge, null), repository::findForUpdate);
        repository.markUsed(use.passkey().id(), use.signCount(), use.backedUp(), Instant.now(clock));
        User user = userRepository.findById(use.passkey().userId()).orElseThrow(PasskeyRejectedException::new);
        return sessionStarter.start(user, userAgent);
    }
}
