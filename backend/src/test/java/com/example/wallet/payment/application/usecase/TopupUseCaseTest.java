package com.example.wallet.payment.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.exception.WalletFrozenException;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.payment.application.port.out.TopupRepository;
import com.example.wallet.payment.domain.model.Topup;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TopupUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-12-19T03:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID WALLET_ID = UUID.randomUUID();
    private static final UUID TOPUP_ID = UUID.randomUUID();

    private final WalletRepository walletRepository = mock(WalletRepository.class);
    private final TopupRepository topupRepository = mock(TopupRepository.class);
    private final LedgerEntryRepository ledgerEntryRepository = mock(LedgerEntryRepository.class);
    private final AuditLogRepository auditLogRepository = mock(AuditLogRepository.class);
    private final WalletMetrics walletMetrics = mock(WalletMetrics.class);
    private final TopupUseCase useCase = new TopupUseCase(
            walletRepository, topupRepository, ledgerEntryRepository, auditLogRepository, walletMetrics);

    @Test
    void shouldCreditWalletWriteLedgerAuditAndMetric() {
        givenWallet("100.00", "ACTIVE");
        given(topupRepository.findByWalletIdAndIdempotencyKey(WALLET_ID, "key-1"))
                .willReturn(Optional.empty());
        given(walletRepository.updateBalance(WALLET_ID, new BigDecimal("350.50")))
                .willReturn(wallet("350.50", "ACTIVE"));
        given(topupRepository.insert(any(), anyString(), anyString(), any()))
                .willAnswer(inv -> topup(inv.getArgument(3), inv.getArgument(2)));

        TopupResult result = useCase.execute(USER_ID, "  key-1 ", new BigDecimal("250.5"), "req-1");

        assertThat(result.topupId()).isEqualTo(TOPUP_ID);
        assertThat(result.amount()).isEqualByComparingTo("250.50");
        assertThat(result.balanceAfter()).isEqualByComparingTo("350.50");
        // The key is trimmed and the amount normalized to scale 2 before hashing and storing.
        then(topupRepository)
                .should()
                .insert(WALLET_ID, "key-1", RequestHashUtil.sha256Hex("TOPUP|250.50"), new BigDecimal("250.50"));
        then(ledgerEntryRepository)
                .should()
                .insert(
                        WALLET_ID,
                        null,
                        "TOPUP",
                        "CREDIT",
                        new BigDecimal("250.50"),
                        new BigDecimal("350.50"),
                        "TOPUP",
                        TOPUP_ID);
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        then(auditLogRepository).should().insert(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("TOPUP_COMPLETED");
        assertThat(audit.getValue().metadataJson()).contains("\"amount\":\"250.50\"", "\"balanceAfter\":\"350.50\"");
        then(walletMetrics).should().topupCompleted(new BigDecimal("250.50"));
    }

    @Test
    void shouldReplaySameKeyAndPayloadWithoutMovingMoney() {
        givenWallet("300.00", "ACTIVE");
        Topup previous = topup(new BigDecimal("200.00"), RequestHashUtil.sha256Hex("TOPUP|200.00"));
        given(topupRepository.findByWalletIdAndIdempotencyKey(WALLET_ID, "key-2"))
                .willReturn(Optional.of(previous));
        given(ledgerEntryRepository.findByReferenceAndWalletId("TOPUP", TOPUP_ID, WALLET_ID))
                .willReturn(Optional.of(new LedgerEntry(
                        UUID.randomUUID(),
                        WALLET_ID,
                        null,
                        "TOPUP",
                        "CREDIT",
                        new BigDecimal("200.00"),
                        new BigDecimal("250.00"),
                        "TOPUP",
                        TOPUP_ID,
                        NOW)));

        // 200 and 200.00 are the same canonical request.
        TopupResult result = useCase.execute(USER_ID, "key-2", new BigDecimal("200"), "req-2");

        assertThat(result.topupId()).isEqualTo(TOPUP_ID);
        // The original balance-after is replayed, not the current balance.
        assertThat(result.balanceAfter()).isEqualByComparingTo("250.00");
        then(walletRepository).should(never()).updateBalance(any(), any());
        then(ledgerEntryRepository).should(never()).insert(any(), any(), any(), any(), any(), any(), any(), any());
        then(walletMetrics).should(never()).topupCompleted(any());
    }

    @Test
    void replayWithoutLedgerRowShouldFallBackToCurrentBalance() {
        givenWallet("300.00", "ACTIVE");
        given(topupRepository.findByWalletIdAndIdempotencyKey(WALLET_ID, "key-2"))
                .willReturn(Optional.of(topup(new BigDecimal("200.00"), RequestHashUtil.sha256Hex("TOPUP|200.00"))));
        given(ledgerEntryRepository.findByReferenceAndWalletId("TOPUP", TOPUP_ID, WALLET_ID))
                .willReturn(Optional.empty());

        TopupResult result = useCase.execute(USER_ID, "key-2", new BigDecimal("200.00"), "req");

        assertThat(result.balanceAfter()).isEqualByComparingTo("300.00");
    }

    @Test
    void sameKeyWithDifferentAmountShouldConflict() {
        givenWallet("300.00", "ACTIVE");
        given(topupRepository.findByWalletIdAndIdempotencyKey(WALLET_ID, "key-3"))
                .willReturn(Optional.of(topup(new BigDecimal("200.00"), RequestHashUtil.sha256Hex("TOPUP|200.00"))));

        assertThatThrownBy(() -> useCase.execute(USER_ID, "key-3", new BigDecimal("201.00"), "req"))
                .isInstanceOf(IdempotencyKeyConflictException.class);
        then(walletRepository).should(never()).updateBalance(any(), any());
    }

    @Test
    void frozenWalletShouldBeRejectedBeforeAnyWrite() {
        givenWallet("300.00", "FROZEN");
        given(topupRepository.findByWalletIdAndIdempotencyKey(WALLET_ID, "key-4"))
                .willReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(USER_ID, "key-4", new BigDecimal("10.00"), "req"))
                .isInstanceOf(WalletFrozenException.class);
        then(walletRepository).should(never()).updateBalance(any(), any());
        then(topupRepository).should(never()).insert(any(), any(), any(), any());
    }

    @Test
    void missingWalletShouldBeNotFound() {
        given(walletRepository.findByUserIdForUpdate(USER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(USER_ID, "key-5", new BigDecimal("10.00"), "req"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void subSatangAmountShouldBeRejected() {
        assertThatThrownBy(() -> useCase.execute(USER_ID, "key-6", new BigDecimal("10.001"), "req"))
                .isInstanceOf(ArithmeticException.class);
        then(walletRepository).should(never()).findByUserIdForUpdate(any());
    }

    private void givenWallet(String balance, String status) {
        given(walletRepository.findByUserIdForUpdate(USER_ID)).willReturn(Optional.of(wallet(balance, status)));
    }

    private static Wallet wallet(String balance, String status) {
        return new Wallet(WALLET_ID, USER_ID, new BigDecimal(balance), "THB", status, NOW, NOW);
    }

    private static Topup topup(BigDecimal amount, String requestHash) {
        return new Topup(TOPUP_ID, WALLET_ID, "key", requestHash, amount, "COMPLETED", NOW);
    }
}
