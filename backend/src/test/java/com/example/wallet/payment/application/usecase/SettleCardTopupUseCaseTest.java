package com.example.wallet.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.matches;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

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
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

class SettleCardTopupUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-31T03:00:00Z");
    private static final String SECRET = "unit-test-webhook-secret-of-32-bytes";
    private static final String PAYLOAD = "{}";
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID WALLET_ID = UUID.randomUUID();
    private static final UUID INTENT_ID = UUID.randomUUID();
    private static final UUID TOPUP_ID = UUID.randomUUID();
    private static final BigDecimal AMOUNT = new BigDecimal("250.00");
    private static final WebhookEvent PAID = new WebhookEvent("evt_1", WebhookEvent.SUCCEEDED, INTENT_ID, null);

    private final UserDirectory userDirectory = mock(UserDirectory.class);
    private final WalletAccounts walletAccounts = mock(WalletAccounts.class);
    private final TopupRepository topupRepository = mock(TopupRepository.class);
    private final LedgerPosting ledgerPosting = mock(LedgerPosting.class);
    private final AuditTrail auditTrail = mock(AuditTrail.class);
    private final SavedCardRepository savedCardRepository = mock(SavedCardRepository.class);
    private final CardTopupIntentRepository intentRepository = mock(CardTopupIntentRepository.class);
    private final WebhookDeliveryRepository deliveryRepository = mock(WebhookDeliveryRepository.class);
    private final WalletMetrics walletMetrics = mock(WalletMetrics.class);
    private final SettleCardTopupUseCase useCase = new SettleCardTopupUseCase(
            userDirectory,
            walletAccounts,
            topupRepository,
            ledgerPosting,
            auditTrail,
            savedCardRepository,
            intentRepository,
            deliveryRepository,
            walletMetrics,
            Clock.fixed(NOW, ZoneOffset.UTC),
            SECRET);

    @BeforeEach
    void setUp() {
        UserAccount user = mock(UserAccount.class);
        given(user.email()).willReturn("alice@example.com");
        given(userDirectory.findById(USER_ID)).willReturn(Optional.of(user));
        given(intentRepository.markFailed(any(), any(), any())).willAnswer(inv -> intent("FAILED", false));
        given(intentRepository.markSucceeded(any(), any(), any())).willAnswer(inv -> intent("SUCCEEDED", false));
        given(topupRepository.insert(any(), any(), any(), any()))
                .willReturn(new Topup(TOPUP_ID, WALLET_ID, "key", "hash", AMOUNT, "COMPLETED", NOW));
        given(ledgerPosting.postTopup(any(), any(), any())).willReturn(wallet("350.00", "ACTIVE"));
    }

    @Test
    void paidEventCreditsTheWalletOnce() {
        givenIntent("PENDING_3DS", false);
        givenWallet("ACTIVE");

        IntentView view = settle(PAID);

        assertThat(view.status()).isEqualTo("SUCCEEDED");
        assertThat(view.balanceAfter()).isEqualByComparingTo("350.00");
        assertThat(view.maskedEmail()).doesNotContain("alice@");
        then(topupRepository)
                .should()
                .insert(WALLET_ID, "card-" + INTENT_ID, RequestHashUtil.sha256Hex("TOPUP|250.00"), AMOUNT);
        then(ledgerPosting).should().postTopup(wallet("100.00", "ACTIVE"), AMOUNT, TOPUP_ID);
        then(intentRepository).should().markSucceeded(INTENT_ID, "evt_1", TOPUP_ID);
        AuditLog audit = recordedAudit();
        assertThat(audit.action()).isEqualTo("CARD_TOPUP_COMPLETED");
        assertThat(audit.metadataJson()).contains("\"amount\":\"250.00\"", "\"balanceAfter\":\"350.00\"");
        then(deliveryRepository).should().insert(INTENT_ID, "evt_1", WebhookEvent.SUCCEEDED, 200, "DELIVERED", null);
        then(walletMetrics).should().topupCompleted(AMOUNT);
        then(savedCardRepository).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @ValueSource(strings = {"SUCCEEDED", "FAILED", "EXPIRED"})
    void settledIntentIsReturnedUnchanged(String status) {
        givenIntent(status, false);

        assertThat(settle(PAID).status()).isEqualTo(status);

        thenNothingWasRecorded();
    }

    @Test
    void frozenWalletFailsTheIntentWithoutACredit() {
        givenIntent("PENDING_3DS", false);
        givenWallet("FROZEN");

        IntentView view = settle(PAID);

        assertThat(view.status()).isEqualTo("FAILED");
        assertThat(view.balanceAfter()).isEqualByComparingTo("100.00");
        thenFailedWith("Wallet is frozen.", WebhookEvent.SUCCEEDED);
    }

    @Test
    void declinedEventKeepsItsReasonAndEscapesItInTheAudit() {
        givenIntent("PENDING_3DS", false);

        IntentView view = settle(new WebhookEvent("evt_1", WebhookEvent.FAILED, INTENT_ID, " Said \"no\" "));

        assertThat(view.status()).isEqualTo("FAILED");
        thenFailedWith("Said \"no\"", WebhookEvent.FAILED);
        assertThat(recordedAudit().metadataJson()).isEqualTo("{\"eventId\":\"evt_1\",\"reason\":\"Said \\\"no\\\"\"}");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void declinedEventWithoutAReasonGetsAGeneralOne(String reason) {
        givenIntent("PENDING_3DS", false);

        settle(new WebhookEvent("evt_1", WebhookEvent.FAILED, INTENT_ID, reason));

        thenFailedWith("Payment declined by card issuer.", WebhookEvent.FAILED);
    }

    @Test
    void savesTheMaskedCardWhenAskedAndThereIsRoom() {
        givenIntent("PENDING_3DS", true);
        givenWallet("ACTIVE");
        given(savedCardRepository.countByUserId(USER_ID)).willReturn(4);

        settle(PAID);

        then(savedCardRepository)
                .should()
                .insertOrFind(
                        eq(USER_ID),
                        matches("tok_[0-9a-f]{24}"),
                        eq("VISA"),
                        eq("4242"),
                        eq(12),
                        eq(2030),
                        eq("Alice"),
                        eq("My Visa"));
    }

    @Test
    void creditsButDoesNotSaveASixthCard() {
        givenIntent("PENDING_3DS", true);
        givenWallet("ACTIVE");
        given(savedCardRepository.countByUserId(USER_ID)).willReturn(5);

        assertThat(settle(PAID).status()).isEqualTo("SUCCEEDED");

        then(savedCardRepository)
                .should(never())
                .insertOrFind(any(), anyString(), any(), any(), anyInt(), anyInt(), any(), any());
    }

    @Test
    void rejectsAWrongOrOldSignatureBeforeReadingAnything() {
        String old = WebhookSignature.sign(SECRET, NOW.getEpochSecond() - 301, PAYLOAD);

        assertThatThrownBy(() -> useCase.execute("t=1,v1=00", PAYLOAD, PAID, "req"))
                .isInstanceOf(InvalidCredentialsException.class);
        assertThatThrownBy(() -> useCase.execute(old, PAYLOAD, PAID, "req"))
                .isInstanceOf(InvalidCredentialsException.class);

        then(intentRepository).shouldHaveNoInteractions();
    }

    @Test
    void rejectsIncompleteAndUnknownEvents() {
        givenIntent("PENDING_3DS", false);

        for (WebhookEvent event : new WebhookEvent[] {
            null,
            new WebhookEvent("evt_1", WebhookEvent.SUCCEEDED, null, null),
            new WebhookEvent(null, WebhookEvent.SUCCEEDED, INTENT_ID, null),
            new WebhookEvent(" ", WebhookEvent.SUCCEEDED, INTENT_ID, null),
            new WebhookEvent("evt_1", "payment_intent.created", INTENT_ID, null)
        }) {
            assertThatThrownBy(() -> settle(event)).isInstanceOf(InvalidInputException.class);
        }
        thenNothingWasRecorded();
    }

    @Test
    void missingIntentUserOrWalletIsNotFound() {
        assertNotFound("TOPUP_INTENT_NOT_FOUND");

        givenIntent("PENDING_3DS", false);
        assertNotFound("WALLET_NOT_FOUND");

        given(userDirectory.findById(USER_ID)).willReturn(Optional.empty());
        assertNotFound("USER_NOT_FOUND");
    }

    private void assertNotFound(String code) {
        assertThatThrownBy(() -> settle(PAID))
                .isInstanceOfSatisfying(
                        ResourceNotFoundException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(code));
    }

    private IntentView settle(WebhookEvent event) {
        String signature = WebhookSignature.sign(SECRET, NOW.getEpochSecond(), PAYLOAD);
        return useCase.execute(signature, PAYLOAD, event, "req-1");
    }

    private void thenFailedWith(String reason, String eventType) {
        then(intentRepository).should().markFailed(INTENT_ID, "evt_1", reason);
        assertThat(recordedAudit().action()).isEqualTo("CARD_TOPUP_FAILED");
        then(deliveryRepository).should().insert(INTENT_ID, "evt_1", eventType, 200, "DELIVERED", reason);
        then(ledgerPosting).shouldHaveNoInteractions();
        then(topupRepository).shouldHaveNoInteractions();
    }

    private void thenNothingWasRecorded() {
        then(ledgerPosting).shouldHaveNoInteractions();
        then(topupRepository).shouldHaveNoInteractions();
        then(auditTrail).shouldHaveNoInteractions();
        then(deliveryRepository).shouldHaveNoInteractions();
    }

    private AuditLog recordedAudit() {
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        then(auditTrail).should().record(audit.capture());
        return audit.getValue();
    }

    private void givenIntent(String status, boolean saveCard) {
        given(intentRepository.findByIdForUpdate(INTENT_ID)).willReturn(Optional.of(intent(status, saveCard)));
    }

    private void givenWallet(String status) {
        given(walletAccounts.lockByUserId(USER_ID)).willReturn(Optional.of(wallet("100.00", status)));
    }

    private static Wallet wallet(String balance, String status) {
        return new Wallet(WALLET_ID, USER_ID, new BigDecimal(balance), "THB", status, NOW, NOW);
    }

    private static CardTopupIntent intent(String status, boolean saveCard) {
        return new CardTopupIntent(
                INTENT_ID,
                WALLET_ID,
                USER_ID,
                "key",
                "hash",
                AMOUNT,
                "VISA",
                "4242",
                12,
                2030,
                "Alice",
                saveCard,
                "My Visa",
                "otp-hash",
                "REF1",
                0,
                NOW.plusSeconds(300),
                status,
                null,
                null,
                null,
                NOW,
                NOW);
    }
}
