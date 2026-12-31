package com.example.wallet.payment.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.api.InvalidCredentialsException;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.payment.application.port.out.CardTopupIntentRepository;
import com.example.wallet.payment.application.port.out.SavedCardRepository;
import com.example.wallet.payment.application.port.out.TopupRepository;
import com.example.wallet.payment.application.port.out.WebhookDeliveryRepository;
import com.example.wallet.payment.domain.model.CardTopupIntent;
import com.example.wallet.payment.domain.model.Topup;
import com.example.wallet.payment.domain.model.WebhookSignature;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import com.example.wallet.shared.application.usecase.JsonText;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Last step of a card top-up, and the only place that credits one: handles the signed webhook of the payment gateway.
 */
@Service
public class SettleCardTopupUseCase {

    private static final int MAX_SAVED_CARDS = 5;
    private static final Duration WEBHOOK_TOLERANCE = Duration.ofMinutes(5);

    private final UserDirectory userDirectory;
    private final WalletAccounts walletAccounts;
    private final TopupRepository topupRepository;
    private final LedgerPosting ledgerPosting;
    private final AuditTrail auditTrail;
    private final SavedCardRepository savedCardRepository;
    private final CardTopupIntentRepository intentRepository;
    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final WalletMetrics walletMetrics;
    private final Clock clock;
    private final String webhookSecret;

    public SettleCardTopupUseCase(
            UserDirectory userDirectory,
            WalletAccounts walletAccounts,
            TopupRepository topupRepository,
            LedgerPosting ledgerPosting,
            AuditTrail auditTrail,
            SavedCardRepository savedCardRepository,
            CardTopupIntentRepository intentRepository,
            WebhookDeliveryRepository webhookDeliveryRepository,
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
        this.walletMetrics = walletMetrics;
        this.clock = clock;
        this.webhookSecret = webhookSecret;
    }

    /**
     * Public webhook settlement handler. Verifies HMAC-SHA256 signature and timestamp window, then atomically and
     * idempotently credits the wallet (or records decline) inside one DB transaction.
     */
    @Transactional
    public IntentView execute(String signatureHeader, String rawPayload, WebhookEvent event, String requestId) {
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
            return IntentView.of(intent, user.email(), null);
        }

        if (WebhookEvent.FAILED.equals(event.type())) {
            String reason =
                    event.failureReason() != null && !event.failureReason().isBlank()
                            ? event.failureReason().trim()
                            : "Payment declined by card issuer.";
            return IntentView.of(fail(intent, event, reason, requestId), user.email(), null);
        }

        if (!WebhookEvent.SUCCEEDED.equals(event.type())) {
            throw new InvalidInputException("Unsupported webhook event type: " + event.type());
        }

        Wallet wallet = walletAccounts
                .lockByUserId(intent.userId())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        if (!"ACTIVE".equals(wallet.status())) {
            return IntentView.of(fail(intent, event, "Wallet is frozen.", requestId), user.email(), wallet.balance());
        }

        return credit(intent, event, wallet, user.email(), requestId);
    }

    private IntentView credit(
            CardTopupIntent intent, WebhookEvent event, Wallet wallet, String email, String requestId) {
        String topupKey = "card-" + intent.id();
        String topupHash = RequestHashUtil.sha256Hex("TOPUP|" + intent.amount().toPlainString());
        Topup topup = topupRepository.insert(wallet.id(), topupKey, topupHash, intent.amount());
        Wallet updatedWallet = ledgerPosting.postTopup(wallet, intent.amount(), topup.id());

        CardTopupIntent succeeded = intentRepository.markSucceeded(intent.id(), event.eventId(), topup.id());

        saveCardIfAsked(intent);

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

        return IntentView.of(succeeded, email, updatedWallet.balance());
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

    private void saveCardIfAsked(CardTopupIntent intent) {
        if (!intent.saveCard() || savedCardRepository.countByUserId(intent.userId()) >= MAX_SAVED_CARDS) {
            return;
        }
        String token = "tok_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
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
}
