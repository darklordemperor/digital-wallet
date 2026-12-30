package com.example.wallet.payment.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.api.InvalidCredentialsException;
import com.example.wallet.identity.api.MfaException;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.ledger.api.WalletFrozenException;
import com.example.wallet.notification.api.EmailSender;
import com.example.wallet.payment.api.WebhookDeliveries;
import com.example.wallet.payment.api.WebhookDelivery;
import com.example.wallet.payment.application.port.out.CardTopupIntentRepository;
import com.example.wallet.payment.application.port.out.SavedCardRepository;
import com.example.wallet.payment.application.port.out.TopupRepository;
import com.example.wallet.payment.application.port.out.WebhookDeliveryRepository;
import com.example.wallet.payment.domain.model.CardTopupIntent;
import com.example.wallet.payment.domain.model.CardValidator;
import com.example.wallet.payment.domain.model.SavedCard;
import com.example.wallet.payment.domain.model.Topup;
import com.example.wallet.payment.domain.model.WebhookSignature;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import com.example.wallet.shared.application.usecase.JsonText;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.PagedResult;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Standard 3DS + signed webhook credit card top-up flow with masked saved cards. Raw PAN and CVV are validated in
 * memory and never stored or logged.
 */
@Service
public class CardTopupUseCase implements WebhookDeliveries {

    private static final int MAX_SAVED_CARDS = 5;
    private static final int MAX_OTP_ATTEMPTS = 5;
    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final Duration WEBHOOK_TOLERANCE = Duration.ofMinutes(5);
    private static final String REF_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private final SecureRandom random = new SecureRandom();
    private final UserDirectory userDirectory;
    private final WalletAccounts walletAccounts;
    private final TopupRepository topupRepository;
    private final LedgerPosting ledgerPosting;
    private final AuditTrail auditTrail;
    private final SavedCardRepository savedCardRepository;
    private final CardTopupIntentRepository intentRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final EmailSender emailSender;
    private final WalletMetrics walletMetrics;
    private final Clock clock;
    private final String webhookSecret;

    public CardTopupUseCase(
            UserDirectory userDirectory,
            WalletAccounts walletAccounts,
            TopupRepository topupRepository,
            LedgerPosting ledgerPosting,
            AuditTrail auditTrail,
            SavedCardRepository savedCardRepository,
            CardTopupIntentRepository intentRepository,
            WebhookDeliveryRepository webhookDeliveryRepository,
            EmailSender emailSender,
            WalletMetrics walletMetrics,
            Clock clock,
            @Value("${wallet.payment-gateway.webhook-secret}") String webhookSecret) {
        this.userDirectory = userDirectory;
        this.walletAccounts = walletAccounts;
        this.topupRepository = topupRepository;
        this.ledgerPosting = ledgerPosting;
        this.auditTrail = auditTrail;
        this.savedCardRepository = savedCardRepository;
        this.intentRepository = intentRepository;
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.emailSender = emailSender;
        this.walletMetrics = walletMetrics;
        this.clock = clock;
        this.webhookSecret = webhookSecret;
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

    public record IntentView(
            UUID intentId,
            String status,
            BigDecimal amount,
            String cardBrand,
            String cardLast4,
            int expMonth,
            int expYear,
            String holderName,
            String otpReference,
            String maskedEmail,
            Instant expiresAt,
            String providerEventId,
            String failureReason,
            UUID topupId,
            BigDecimal balanceAfter) {}

    public record WebhookEvent(String eventId, String type, UUID intentId, String failureReason) {}

    @Override
    @Transactional(readOnly = true)
    public PagedResult<WebhookDelivery> listWebhookDeliveries(int page, int size) {
        return webhookDeliveryRepository.findRecent(page, size);
    }

    /**
     * Replays a delivery through the normal handler. Only handled deliveries are recorded, so the intent is already
     * settled and the replay never moves money: it counts the attempt and keeps the recorded reason.
     */
    @Override
    @Transactional
    public WebhookDelivery retryWebhookDelivery(UUID deliveryId, String requestId) {
        WebhookDelivery existing = webhookDeliveryRepository
                .findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("WEBHOOK_NOT_FOUND", "Webhook delivery not found."));
        String rawPayload = buildWebhookJson(
                existing.eventId(), existing.eventType(), existing.intentId(), existing.errorMessage());
        String signature =
                WebhookSignature.sign(webhookSecret, Instant.now(clock).getEpochSecond(), rawPayload);
        processSignedWebhook(
                signature,
                rawPayload,
                new WebhookEvent(
                        existing.eventId(), existing.eventType(), existing.intentId(), existing.errorMessage()),
                requestId);
        return webhookDeliveryRepository.recordRetry(deliveryId, 200, "DELIVERED", existing.errorMessage());
    }

    @Transactional(readOnly = true)
    public List<SavedCard> listSavedCards(UUID userId) {
        return savedCardRepository.findByUserId(userId);
    }

    @Transactional
    public void deleteSavedCard(UUID userId, UUID cardId) {
        if (!savedCardRepository.delete(cardId, userId)) {
            throw new ResourceNotFoundException("CARD_NOT_FOUND", "Saved card not found.");
        }
    }

    @Transactional
    public IntentView createIntent(UUID userId, String idempotencyKey, CreateIntentCommand cmd, String requestId) {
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
            return toView(prev, user.email(), null);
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

        String subject = "3DS verification code (ref " + otpRef + ")";
        String body = "Your card issuer 3DS one-time code is " + otpCode + ".\n\n"
                + "Merchant: Digital Wallet Top Up\n"
                + "Card: " + card.brand() + " •••• " + card.last4() + "\n"
                + "Amount: " + amount.toPlainString() + " THB\n"
                + "Reference: " + otpRef + ". Expires in 5 minutes.";
        emailSender.send(userId, user.email(), subject, body);

        auditTrail.record(new AuditLog(
                userId,
                "CARD_TOPUP_INITIATED",
                "CARD_TOPUP_INTENT",
                created.id(),
                requestId,
                "{\"amount\":\"" + amount.toPlainString() + "\",\"brand\":\"" + card.brand() + "\",\"last4\":\""
                        + card.last4() + "\"}"));

        return toView(created, user.email(), null);
    }

    @Transactional(readOnly = true)
    public IntentView getIntent(UUID userId, UUID intentId) {
        UserAccount user = userDirectory
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        CardTopupIntent intent = intentRepository
                .findByIdAndUserId(intentId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("TOPUP_INTENT_NOT_FOUND", "Top-up intent not found."));
        return toView(intent, user.email(), null);
    }

    /**
     * Mock 3DS ACS verification. When verified (or when simulating a bank decline), signs a real HMAC-SHA256 webhook
     * payload and delivers it to the same webhook settlement handler used by external webhook POSTs.
     */
    @Transactional(noRollbackFor = MfaException.class)
    public IntentView verify3ds(UUID userId, UUID intentId, String rawOtp, boolean simulateDecline, String requestId) {
        UserAccount user = userDirectory
                .findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));
        CardTopupIntent intent = intentRepository
                .findByIdForUpdate(intentId)
                .filter(i -> i.userId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException("TOPUP_INTENT_NOT_FOUND", "Top-up intent not found."));

        if (!"PENDING_3DS".equals(intent.status())) {
            return toView(intent, user.email(), null);
        }

        Instant now = Instant.now(clock);
        if (now.isAfter(intent.expiresAt())) {
            intentRepository.markExpired(intent.id());
            throw new MfaException("OTP_EXPIRED", "3DS code has expired. Start a new top-up.");
        }

        if (!simulateDecline) {
            if (intent.otpAttempts() >= MAX_OTP_ATTEMPTS) {
                intentRepository.markFailed(intent.id(), null, "Maximum 3DS attempts exceeded.");
                throw new MfaException("OTP_INVALID", "Too many wrong 3DS codes. Start a new top-up.");
            }
            String code = rawOtp == null ? "" : rawOtp.trim();
            String candidateHash = RequestHashUtil.sha256Hex(intent.otpRef() + ":" + code);
            if (!candidateHash.equals(intent.otpHash())) {
                int attempts = intentRepository.incrementOtpAttempts(intent.id());
                if (attempts >= MAX_OTP_ATTEMPTS) {
                    intentRepository.markFailed(intent.id(), null, "Maximum 3DS attempts exceeded.");
                }
                throw new MfaException("OTP_INVALID", "Invalid 3DS verification code.");
            }
        }

        // Mock payment gateway signs and emits a standard webhook event.
        String eventId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        String eventType = simulateDecline ? "payment_intent.failed" : "payment_intent.succeeded";
        String reason = simulateDecline ? "Card declined by issuing bank (simulated 3DS failure)." : null;
        String rawPayload = buildWebhookJson(eventId, eventType, intent.id(), reason);
        String signature = WebhookSignature.sign(webhookSecret, now.getEpochSecond(), rawPayload);

        return processSignedWebhook(
                signature, rawPayload, new WebhookEvent(eventId, eventType, intent.id(), reason), requestId);
    }

    /**
     * Public webhook settlement handler. Verifies HMAC-SHA256 signature and timestamp window, then atomically and
     * idempotently credits the wallet (or records decline) inside one DB transaction.
     */
    @Transactional
    public IntentView processSignedWebhook(
            String signatureHeader, String rawPayload, WebhookEvent event, String requestId) {
        Instant now = Instant.now(clock);
        if (!WebhookSignature.verify(webhookSecret, signatureHeader, rawPayload, now, WEBHOOK_TOLERANCE)) {
            throw new InvalidCredentialsException();
        }
        if (event == null
                || event.intentId() == null
                || event.eventId() == null
                || event.eventId().isBlank()) {
            throw new InvalidInputException("Webhook payload is missing eventId or intentId.");
        }

        CardTopupIntent intent = intentRepository
                .findByIdForUpdate(event.intentId())
                .orElseThrow(() -> new ResourceNotFoundException("TOPUP_INTENT_NOT_FOUND", "Top-up intent not found."));
        UserAccount user = userDirectory
                .findById(intent.userId())
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "User not found."));

        // Idempotent webhook replay: already settled -> return current state without crediting again.
        if (!"PENDING_3DS".equals(intent.status())) {
            return toView(intent, user.email(), null);
        }

        if ("payment_intent.failed".equals(event.type())) {
            String reason =
                    event.failureReason() != null && !event.failureReason().isBlank()
                            ? event.failureReason().trim()
                            : "Payment declined by card issuer.";
            return toView(fail(intent, event, reason, requestId), user.email(), null);
        }

        if (!"payment_intent.succeeded".equals(event.type())) {
            throw new InvalidInputException("Unsupported webhook event type: " + event.type());
        }

        Wallet wallet = walletAccounts
                .lockByUserId(intent.userId())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        if (!"ACTIVE".equals(wallet.status())) {
            return toView(fail(intent, event, "Wallet is frozen.", requestId), user.email(), wallet.balance());
        }

        String topupKey = "card-" + intent.id();
        String topupHash = RequestHashUtil.sha256Hex("TOPUP|" + intent.amount().toPlainString());
        Topup topup = topupRepository.insert(wallet.id(), topupKey, topupHash, intent.amount());
        Wallet updatedWallet = ledgerPosting.postTopup(wallet, intent.amount(), topup.id());

        CardTopupIntent succeeded = intentRepository.markSucceeded(intent.id(), event.eventId(), topup.id());

        if (intent.saveCard() && savedCardRepository.countByUserId(intent.userId()) < MAX_SAVED_CARDS) {
            String token =
                    "tok_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
            savedCardRepository.insertOrFind(
                    intent.userId(),
                    token,
                    intent.cardBrand(),
                    intent.cardLast4(),
                    intent.expMonth(),
                    intent.expYear(),
                    intent.holderName(),
                    intent.cardNickname());
        }

        String metadataJson = "{\"intentId\":\"" + intent.id()
                + "\",\"eventId\":\"" + event.eventId()
                + "\",\"brand\":\"" + intent.cardBrand()
                + "\",\"last4\":\"" + intent.cardLast4()
                + "\",\"amount\":\"" + intent.amount().toPlainString()
                + "\",\"balanceAfter\":\"" + updatedWallet.balance().toPlainString() + "\"}";
        auditTrail.record(
                new AuditLog(intent.userId(), "CARD_TOPUP_COMPLETED", "TOPUP", topup.id(), requestId, metadataJson));
        webhookDeliveryRepository.insert(intent.id(), event.eventId(), event.type(), 200, "DELIVERED", null);
        walletMetrics.topupCompleted(intent.amount());

        return toView(succeeded, user.email(), updatedWallet.balance());
    }

    /** Ends the intent without a credit. The delivery itself was handled, so it is recorded as delivered. */
    private CardTopupIntent fail(CardTopupIntent intent, WebhookEvent event, String reason, String requestId) {
        CardTopupIntent failed = intentRepository.markFailed(intent.id(), event.eventId(), reason);
        auditTrail.record(new AuditLog(
                intent.userId(),
                "CARD_TOPUP_FAILED",
                "CARD_TOPUP_INTENT",
                intent.id(),
                requestId,
                "{\"eventId\":\"" + JsonText.escape(event.eventId()) + "\",\"reason\":\"" + JsonText.escape(reason)
                        + "\"}"));
        webhookDeliveryRepository.insert(intent.id(), event.eventId(), event.type(), 200, "DELIVERED", reason);
        return failed;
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

    private IntentView toView(CardTopupIntent i, String email, BigDecimal balanceAfter) {
        return new IntentView(
                i.id(),
                i.status(),
                i.amount(),
                i.cardBrand(),
                i.cardLast4(),
                i.expMonth(),
                i.expYear(),
                i.holderName(),
                i.otpRef(),
                CardValidator.maskEmail(email),
                i.expiresAt(),
                i.providerEventId(),
                i.failureReason(),
                i.topupId(),
                balanceAfter);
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

    private static String buildWebhookJson(String eventId, String type, UUID intentId, String reason) {
        String reasonJson = reason == null ? "null" : "\"" + reason.replace("\"", "'") + "\"";
        return "{\"eventId\":\"" + eventId
                + "\",\"type\":\"" + type
                + "\",\"intentId\":\"" + intentId
                + "\",\"failureReason\":" + reasonJson + "}";
    }

    private record CardDetails(String brand, String last4, int expMonth, int expYear, String holderName) {}
}
