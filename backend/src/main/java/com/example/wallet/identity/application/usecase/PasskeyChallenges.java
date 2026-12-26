package com.example.wallet.identity.application.usecase;

import com.example.wallet.identity.application.port.out.PasskeyRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Random numbers that a device has to sign. Runs in the caller's transaction. */
@Component
class PasskeyChallenges {

    static final Duration VALIDITY = Duration.ofMinutes(5);

    private final PasskeyRepository repository;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    PasskeyChallenges(PasskeyRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** {@code userId} is null for a sign-in. */
    String create(UUID userId) {
        byte[] challenge = new byte[32];
        random.nextBytes(challenge);
        repository.insertChallenge(challenge, userId, Instant.now(clock).plus(VALIDITY));
        return base64Url(challenge);
    }

    boolean redeem(byte[] challenge, UUID userId) {
        return repository.redeemChallenge(challenge, userId, Instant.now(clock));
    }

    static String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
