package com.example.wallet.transfer.application.usecase;

import com.example.wallet.identity.api.MfaException;
import com.example.wallet.identity.api.MfaVerification;
import com.example.wallet.identity.api.StepUpCheck;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.recipient.api.RecipientDirectory;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.recipient.api.ResolvedRecipient;
import com.example.wallet.recipient.api.SelfTransferNotAllowedException;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.NameMasking;
import com.example.wallet.transfer.api.TransferConfirmation.Method;
import com.example.wallet.transfer.api.TransferConfirmation.OtpRequest;
import com.example.wallet.transfer.application.port.out.TransferOtpRepository;
import com.example.wallet.transfer.domain.exception.TransferOtpException;
import com.example.wallet.transfer.domain.model.TransferOtpChallenge;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirms each user-initiated transfer with a one-time code. Users with 2FA use their authenticator app; everyone
 * else gets a 6-digit code by (mock) email, bound to the recipient and amount it was requested for. Disabled with
 * {@code wallet.transfer.otp-required=false}, in which case only the 2FA step-up for large amounts applies.
 */
@Service
public class TransferOtpService {

    static final Duration TTL = Duration.ofMinutes(5);
    static final int MAX_ATTEMPTS = 5;
    private static final String REFERENCE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final TransferOtpRepository otpRepository;
    private final EmailSender emailSender;
    private final UserDirectory userDirectory;
    private final RecipientDirectory recipientDirectory;
    private final MfaVerification mfaVerification;
    private final StepUpCheck stepUpCheck;
    private final PersonalDataCipher personalDataCipher;
    private final Clock clock;
    private final boolean otpRequired;
    private final SecureRandom random = new SecureRandom();

    public TransferOtpService(
            TransferOtpRepository otpRepository,
            EmailSender emailSender,
            UserDirectory userDirectory,
            RecipientDirectory recipientDirectory,
            MfaVerification mfaVerification,
            StepUpCheck stepUpCheck,
            PersonalDataCipher personalDataCipher,
            Clock clock,
            @Value("${wallet.transfer.otp-required:true}") boolean otpRequired) {
        this.otpRepository = otpRepository;
        this.emailSender = emailSender;
        this.userDirectory = userDirectory;
        this.recipientDirectory = recipientDirectory;
        this.mfaVerification = mfaVerification;
        this.stepUpCheck = stepUpCheck;
        this.personalDataCipher = personalDataCipher;
        this.clock = clock;
        this.otpRequired = otpRequired;
    }

    /** Issues a code for a transfer the user is about to confirm. */
    @Transactional
    public OtpRequest request(UUID userId, RecipientRef recipient, BigDecimal rawAmount) {
        ResolvedRecipient resolved = recipientDirectory.resolve(recipient);
        if (resolved.user().id().equals(userId)) {
            throw new SelfTransferNotAllowedException();
        }
        String name = NameMasking.mask(resolved.user().fullName());
        return issue(userId, recipient, recipientDirectory.display(recipient) + " (" + name + ")", rawAmount);
    }

    /** @param display how the email names the recipient */
    OtpRequest issue(UUID userId, RecipientRef recipient, String display, BigDecimal rawAmount) {
        BigDecimal amount = RequestHashUtil.normalizeMoney(rawAmount);
        UserAccount user = userDirectory
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        if (!otpRequired) {
            return new OtpRequest(Method.NONE, null, null, null, 0);
        }
        if (mfaVerification.isEnabled(userId)) {
            return new OtpRequest(Method.TOTP, null, null, null, TTL.toSeconds());
        }

        UUID id = otpRepository.newId();
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        String reference = reference();
        Instant expiresAt = Instant.now(clock).plus(TTL);
        otpRepository.insert(id, userId, codeHash(id, code), fingerprint(recipient, amount), reference, expiresAt);

        String body = "Your Digital Wallet one-time code is " + code + ".\n\n"
                + "It confirms a transfer of " + amount.toPlainString() + " THB to "
                + display + ".\nReference: " + reference + ". The code expires in " + TTL.toMinutes() + " minutes.\n\n"
                + "If you did not start this transfer, do not share the code and change your password.";
        emailSender.send(userId, user.email(), "Your transfer code (ref " + reference + ")", body);
        return new OtpRequest(Method.EMAIL, id, maskEmail(user.email()), reference, TTL.toSeconds());
    }

    /**
     * Checks the code for a user-initiated transfer. Called inside the transfer transaction before any money moves;
     * a wrong code still counts as an attempt ({@code TransferUseCase} does not roll back on {@link
     * TransferOtpException}).
     */
    public void authorize(UUID userId, RecipientRef recipient, BigDecimal amount, UUID challengeId, String otp) {
        if (!otpRequired) {
            stepUpCheck.check(userId, amount, otp);
            return;
        }
        if (mfaVerification.isEnabled(userId)) {
            if (otp == null || otp.isBlank()) {
                throw MfaException.required();
            }
            if (!mfaVerification.verify(userId, otp)) {
                throw MfaException.invalid();
            }
            return;
        }
        if (challengeId == null || otp == null || otp.isBlank()) {
            throw TransferOtpException.required();
        }
        Instant now = Instant.now(clock);
        TransferOtpChallenge challenge = otpRepository
                .findForUpdate(challengeId, userId)
                .filter(c -> c.usable(now, MAX_ATTEMPTS))
                .orElseThrow(TransferOtpException::expired);
        boolean sameTransfer = challenge.fingerprint().equals(fingerprint(recipient, amount));
        boolean codeMatches = MessageDigest.isEqual(
                challenge.codeHash().getBytes(StandardCharsets.US_ASCII),
                codeHash(challengeId, otp.trim()).getBytes(StandardCharsets.US_ASCII));
        if (!sameTransfer || !codeMatches) {
            otpRepository.incrementAttempts(challengeId);
            throw TransferOtpException.invalid();
        }
        otpRepository.consume(challengeId, now);
    }

    static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    private static String codeHash(UUID challengeId, String code) {
        return RequestHashUtil.sha256Hex("OTP|" + challengeId + "|" + code);
    }

    private String fingerprint(RecipientRef recipient, BigDecimal amount) {
        return personalDataCipher.index(RequestHashUtil.sha256Hex(recipient.canonical() + "|"
                + RequestHashUtil.normalizeMoney(amount).toPlainString()));
    }

    private String reference() {
        StringBuilder ref = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            ref.append(REFERENCE_ALPHABET.charAt(random.nextInt(REFERENCE_ALPHABET.length())));
        }
        return ref.toString();
    }
}
