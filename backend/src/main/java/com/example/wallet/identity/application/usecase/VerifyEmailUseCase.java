package com.example.wallet.identity.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.EmailLinkPurpose;
import com.example.wallet.identity.domain.model.UserProfile;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The proof that the address of an account belongs to its user: only they can open the link. */
@Service
public class VerifyEmailUseCase {

    private final UserRepository userRepository;
    private final EmailLinks emailLinks;
    private final EmailSender emailSender;
    private final AuditTrail auditTrail;
    private final Clock clock;

    public VerifyEmailUseCase(
            UserRepository userRepository,
            EmailLinks emailLinks,
            EmailSender emailSender,
            AuditTrail auditTrail,
            Clock clock) {
        this.userRepository = userRepository;
        this.emailLinks = emailLinks;
        this.emailSender = emailSender;
        this.auditTrail = auditTrail;
        this.clock = clock;
    }

    /** Does nothing if the address is verified or a link was sent a moment ago. */
    @Transactional
    public void sendLink(UUID userId) {
        UserProfile profile = userRepository
                .findProfileById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found"));
        if (profile.emailVerified()) {
            return;
        }
        emailLinks
                .create(userId, EmailLinkPurpose.VERIFY_EMAIL, "/auth/verify")
                .ifPresent(link -> emailSender.sendOutside(
                        userId,
                        profile.email(),
                        "Confirm your email address",
                        "Please confirm that this is the address of your Digital Wallet:\n\n" + link
                                + "\n\nThe link works once, for one day. If you have no Digital Wallet, somebody typed"
                                + " your address by mistake. Then do not open it."));
    }

    @Transactional
    public void confirm(String token, String requestId) {
        UUID userId = emailLinks.redeem(token, EmailLinkPurpose.VERIFY_EMAIL);
        userRepository.markEmailVerified(userId, Instant.now(clock));
        auditTrail.record(new AuditLog(userId, "EMAIL_VERIFIED", "USER", userId, requestId, "{}"));
    }
}
