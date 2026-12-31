package com.example.wallet.payment.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.ledger.api.WalletFrozenException;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.payment.application.port.out.CardTopupIntentRepository;
import com.example.wallet.payment.application.port.out.SavedCardRepository;
import com.example.wallet.payment.domain.model.CardTopupIntent;
import com.example.wallet.payment.domain.model.CardValidator;
import com.example.wallet.payment.domain.model.SavedCard;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * First step of a card top-up: checks the card, creates the intent and sends the 3DS code. No money moves yet. Raw PAN
 * and CVV are validated in memory and never stored or logged.
 */
@Service
public class StartCardTopupUseCase {

    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final String REF_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private final SecureRandom random = new SecureRandom();
    private final UserDirectory userDirectory;
    private final WalletAccounts walletAccounts;
    private final SavedCardRepository savedCardRepository;
    private final CardTopupIntentRepository intentRepository;
    private final EmailSender emailSender;
    private final AuditTrail auditTrail;
    private final Clock clock;

    public StartCardTopupUseCase(
            UserDirectory userDirectory,
            WalletAccounts walletAccounts,
            SavedCardRepository savedCardRepository,
            CardTopupIntentRepository intentRepository,
            EmailSender emailSender,
            AuditTrail auditTrail,
            Clock clock) {
        this.userDirectory = userDirectory;
        this.walletAccounts = walletAccounts;
        this.savedCardRepository = savedCardRepository;
        this.intentRepository = intentRepository;
        this.emailSender = emailSender;
        this.auditTrail = auditTrail;
        this.clock = clock;
    }

    public record CreateIntentCommand(
            UUID savedCardId,
            String cardNumber,
            Integer expMonth,
            Integer expYear,
            String cvv,
            String holderName,
            BigDecimal amount,
            boolean saveCard,
            String nickname) {}

    @Transactional
    public IntentView execute(UUID userId, String idempotencyKey, CreateIntentCommand cmd, String requestId) {
        BigDecimal amount = RequestHashUtil.normalizeMoney(cmd.amount());
        String trimmedKey = idempotencyKey.trim();

        UserAccount user = userDirectory
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        Wallet wallet = walletAccounts
                .lockByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));

        CardDetails card = resolveCard(userId, cmd);
        String requestHash = RequestHashUtil.sha256Hex("CARD_TOPUP|" + amount.toPlainString() + "|" + card.brand() + "|"
                + card.last4() + "|" + card.expMonth() + "|" + card.expYear());

        Optional<CardTopupIntent> existing = intentRepository.findByWalletIdAndIdempotencyKey(wallet.id(), trimmedKey);
        if (existing.isPresent()) {
            CardTopupIntent prev = existing.get();
            if (!prev.requestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException(trimmedKey);
            }
            return IntentView.of(prev, user.email(), null);
        }
        // After the replay check: a repeated request gets its first result, whatever the wallet's status is now.
        if (!"ACTIVE".equals(wallet.status())) {
            throw new WalletFrozenException();
        }

        String otpCode = String.format("%06d", random.nextInt(1_000_000));
        String otpRef = randomRef();
        Instant expiresAt = Instant.now(clock).plus(OTP_TTL);
        String otpHash = RequestHashUtil.sha256Hex(otpRef + ":" + otpCode);

        CardTopupIntent created = intentRepository.insert(
                wallet.id(),
                userId,
                trimmedKey,
                requestHash,
                amount,
                card.brand(),
                card.last4(),
                card.expMonth(),
                card.expYear(),
                card.holderName(),
                cmd.saveCard() && cmd.savedCardId() == null,
                normalizeOptional(cmd.nickname()),
                otpHash,
                otpRef,
                expiresAt);

        sendCode(user, card, amount, otpRef, otpCode);

        auditTrail.record(new AuditLog(
                userId,
                "CARD_TOPUP_INITIATED",
                "CARD_TOPUP_INTENT",
                created.id(),
                requestId,
                "{\"amount\":\"" + amount.toPlainString() + "\",\"brand\":\"" + card.brand() + "\",\"last4\":\""
                        + card.last4() + "\"}"));

        return IntentView.of(created, user.email(), null);
    }

    private void sendCode(UserAccount user, CardDetails card, BigDecimal amount, String otpRef, String otpCode) {
        String subject = "3DS verification code (ref " + otpRef + ")";
        String body = "Your card issuer 3DS one-time code is " + otpCode + ".\n\n"
                + "Merchant: Digital Wallet Top Up\n"
                + "Card: " + card.brand() + " •••• " + card.last4() + "\n"
                + "Amount: " + amount.toPlainString() + " THB\n"
                + "Reference: " + otpRef + ". Expires in 5 minutes.";
        emailSender.send(user.id(), user.email(), subject, body);
    }

    private CardDetails resolveCard(UUID userId, CreateIntentCommand cmd) {
        YearMonth nowYm = YearMonth.from(Instant.now(clock).atZone(ZoneOffset.UTC));
        CardValidator.validateCvv(cmd.cvv());
        if (cmd.savedCardId() != null) {
            SavedCard saved = savedCardRepository
                    .findByIdAndUserId(cmd.savedCardId(), userId)
                    .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Saved card not found."));
            CardValidator.validateExpiry(saved.expMonth(), saved.expYear(), nowYm);
            return new CardDetails(saved.brand(), saved.last4(), saved.expMonth(), saved.expYear(), saved.holderName());
        }
        CardValidator.ParsedCard parsed = CardValidator.validateCardNumber(cmd.cardNumber());
        if (cmd.expMonth() == null || cmd.expYear() == null) {
            throw new InvalidInputException("Card expiry month and year are required.");
        }
        int normalizedYear = cmd.expYear() < 100 ? 2000 + cmd.expYear() : cmd.expYear();
        CardValidator.validateExpiry(cmd.expMonth(), normalizedYear, nowYm);
        String holder = cmd.holderName() == null ? "" : cmd.holderName().trim();
        if (holder.isBlank()) {
            throw new InvalidInputException("Cardholder name is required.");
        }
        return new CardDetails(parsed.brand(), parsed.last4(), cmd.expMonth(), normalizedYear, holder);
    }

    private String randomRef() {
        StringBuilder sb = new StringBuilder(4);
        for (int i = 0; i < 4; i++) {
            sb.append(REF_ALPHABET.charAt(random.nextInt(REF_ALPHABET.length())));
        }
        return sb.toString();
    }

    private static String normalizeOptional(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private record CardDetails(String brand, String last4, int expMonth, int expYear, String holderName) {}
}
