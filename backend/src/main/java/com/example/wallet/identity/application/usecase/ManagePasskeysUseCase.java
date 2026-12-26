package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.PasskeyRepository;
import com.example.wallet.identity.application.port.out.PasskeyVerifier;
import com.example.wallet.identity.application.port.out.PasswordHasher;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.exception.PasskeyRejectedException;
import com.example.wallet.identity.domain.exception.PasswordChangeRejectedException;
import com.example.wallet.identity.domain.model.Passkey;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.nio.ByteBuffer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The passkeys of the signed-in user. */
@Service
public class ManagePasskeysUseCase {

    static final String SITE_NAME = "Digital Wallet";
    private static final int ES256 = -7;
    private static final int RS256 = -257;

    private final PasskeyRepository repository;
    private final PasskeyChallenges challenges;
    private final PasskeyVerifier verifier;
    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final EmailSender emailSender;
    private final AuditTrail auditTrail;

    public ManagePasskeysUseCase(
            PasskeyRepository repository,
            PasskeyChallenges challenges,
            PasskeyVerifier verifier,
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            EmailSender emailSender,
            AuditTrail auditTrail) {
        this.repository = repository;
        this.challenges = challenges;
        this.verifier = verifier;
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.emailSender = emailSender;
        this.auditTrail = auditTrail;
    }

    public record PasskeyView(UUID id, String name, boolean backedUp, Instant createdAt, Instant lastUsedAt) {}

    @Transactional(readOnly = true)
    public List<PasskeyView> list(UUID userId) {
        return repository.findByUser(userId).stream()
                .map(p -> new PasskeyView(p.id(), p.name(), p.backedUp(), p.createdAt(), p.lastUsedAt()))
                .toList();
    }

    /** Needs the password: otherwise whoever finds an unlocked page gets a way in that stays. */
    @Transactional
    public PasskeyOptions.Creation start(UUID userId, String password) {
        User user = userRepository
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        if (!passwordHasher.matches(password, user.passwordHash())) {
            throw PasswordChangeRejectedException.currentPasswordIncorrect();
        }
        return new PasskeyOptions.Creation(
                new PasskeyOptions.RelyingParty(verifier.domain(), SITE_NAME),
                new PasskeyOptions.PasskeyUser(userHandle(userId), user.email(), user.fullName()),
                challenges.create(userId),
                List.of(
                        new PasskeyOptions.KeyType("public-key", ES256),
                        new PasskeyOptions.KeyType("public-key", RS256)),
                PasskeyChallenges.VALIDITY.toMillis(),
                // The device says so instead of making a second passkey for the same account.
                repository.findByUser(userId).stream()
                        .map(Passkey::credentialId)
                        .map(PasskeyChallenges::base64Url)
                        .map(id -> new PasskeyOptions.Descriptor("public-key", id))
                        .toList(),
                // residentKey: the device remembers the account, so signing in needs no email.
                new PasskeyOptions.Selection("required", "required"),
                "none");
    }

    // noRollbackFor: a challenge is used up by a wrong answer too.
    @Transactional(noRollbackFor = PasskeyRejectedException.class)
    public void finish(UUID userId, String credentialJson, String name, String requestId) {
        User user = userRepository.findById(userId).orElseThrow(PasskeyRejectedException::new);
        PasskeyVerifier.NewPasskey passkey =
                verifier.verifyNew(credentialJson, challenge -> challenges.redeem(challenge, userId));
        if (!repository.insert(
                userId,
                passkey.credentialId(),
                passkey.publicKey(),
                passkey.signCount(),
                passkey.backedUp(),
                name.strip())) {
            throw new PasskeyRejectedException();
        }
        emailSender.sendOutside(
                userId,
                user.email(),
                "A passkey was added",
                "A new passkey can now open your Digital Wallet, without your password.\n\n"
                        + "If it was not you, sign in, remove it on the account page, and change your password.");
        audit(userId, "PASSKEY_ADDED", requestId);
    }

    @Transactional
    public void remove(UUID userId, UUID passkeyId, String requestId) {
        if (!repository.delete(passkeyId, userId)) {
            throw new ResourceNotFoundException("PASSKEY_NOT_FOUND", "This passkey does not exist any more.");
        }
        audit(userId, "PASSKEY_REMOVED", requestId);
    }

    private void audit(UUID userId, String action, String requestId) {
        auditTrail.record(new AuditLog(userId, action, "USER", userId, requestId, "{}"));
    }

    private static String userHandle(UUID userId) {
        return PasskeyChallenges.base64Url(ByteBuffer.allocate(16)
                .putLong(userId.getMostSignificantBits())
                .putLong(userId.getLeastSignificantBits())
                .array());
    }
}
