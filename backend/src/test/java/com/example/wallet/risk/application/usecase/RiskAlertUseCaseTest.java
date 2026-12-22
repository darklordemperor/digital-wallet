package com.example.wallet.risk.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.application.usecase.ChangeWalletStatusUseCase;
import com.example.wallet.risk.application.port.out.RiskAlertRepository;
import com.example.wallet.risk.domain.model.RiskAlert;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.PagedResult;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class RiskAlertUseCaseTest {

    private static final Instant OCCURRED_AT = Instant.parse("2026-12-19T03:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID WALLET_ID = UUID.randomUUID();
    private static final UUID TRANSFER_ID = UUID.randomUUID();

    private final RiskAlertRepository riskAlerts = mock(RiskAlertRepository.class);
    private final WalletRepository wallets = mock(WalletRepository.class);
    private final ChangeWalletStatusUseCase changeWalletStatus = mock(ChangeWalletStatusUseCase.class);
    private final AuditLogRepository auditLogs = mock(AuditLogRepository.class);
    private final RiskAlertUseCase useCase =
            new RiskAlertUseCase(riskAlerts, changeWalletStatus, auditLogs, wallets, new BigDecimal("50000.00"));

    @BeforeEach
    void setUp() {
        given(wallets.findDailyTransferLimit(WALLET_ID)).willReturn(Optional.empty());
    }

    @Test
    void amountAtEightyPercentOfDefaultLimitRaisesHighAmountAlert() {
        useCase.evaluateTransfer(USER_ID, WALLET_ID, TRANSFER_ID, new BigDecimal("40000.00"), OCCURRED_AT);

        then(riskAlerts)
                .should()
                .insert(eq(USER_ID), eq(WALLET_ID), eq(TRANSFER_ID), eq("HIGH_AMOUNT_RATIO"), eq("HIGH"), anyString());
    }

    @Test
    void amountJustBelowEightyPercentRaisesNothing() {
        useCase.evaluateTransfer(USER_ID, WALLET_ID, TRANSFER_ID, new BigDecimal("39999.99"), OCCURRED_AT);

        then(riskAlerts).should(never()).insert(any(), any(), any(), any(), any(), any());
    }

    @Test
    void customWalletLimitIsUsedInsteadOfDefault() {
        given(wallets.findDailyTransferLimit(WALLET_ID)).willReturn(Optional.of(new BigDecimal("1000.00")));

        useCase.evaluateTransfer(USER_ID, WALLET_ID, TRANSFER_ID, new BigDecimal("800.00"), OCCURRED_AT);

        then(riskAlerts).should().insert(any(), any(), any(), eq("HIGH_AMOUNT_RATIO"), any(), anyString());
    }

    @Test
    void velocityWindowIsAnchoredOnTheTransferTimeNotOnNow() {
        // Three transfers in [t-60s, t] (this one included) is a burst.
        given(riskAlerts.countTransfersBetween(WALLET_ID, OCCURRED_AT.minusSeconds(60), OCCURRED_AT))
                .willReturn(3L);

        useCase.evaluateTransfer(USER_ID, WALLET_ID, TRANSFER_ID, new BigDecimal("10.00"), OCCURRED_AT);

        then(riskAlerts)
                .should()
                .insert(eq(USER_ID), eq(WALLET_ID), eq(TRANSFER_ID), eq("VELOCITY_BURST"), eq("MEDIUM"), anyString());
    }

    @Test
    void twoTransfersInTheWindowAreNotABurst() {
        given(riskAlerts.countTransfersBetween(any(), any(), any())).willReturn(2L);

        useCase.evaluateTransfer(USER_ID, WALLET_ID, TRANSFER_ID, new BigDecimal("10.00"), OCCURRED_AT);

        then(riskAlerts).should(never()).insert(any(), any(), any(), eq("VELOCITY_BURST"), any(), any());
    }

    @Test
    void listShouldNormalizeStatusFilterAndTreatBlankAsAll() {
        PagedResult<RiskAlert> page = new PagedResult<>(List.of(), 0, 20, 0, 0);
        given(riskAlerts.findByStatus("OPEN", 0, 20)).willReturn(page);
        given(riskAlerts.findByStatus(null, 1, 10)).willReturn(page);

        assertThat(useCase.list("  open ", 0, 20)).isSameAs(page);
        assertThat(useCase.list("   ", 1, 10)).isSameAs(page);
        assertThat(useCase.list(null, 1, 10)).isSameAs(page);
    }

    @Test
    void dismissShouldResolveOpenAlertAndAudit() {
        UUID alertId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        RiskAlert resolved = alert(alertId, "DISMISSED");
        given(riskAlerts.findById(alertId)).willReturn(Optional.of(alert(alertId, "OPEN")));
        given(riskAlerts.resolve(alertId, "DISMISSED", adminId)).willReturn(resolved);

        assertThat(useCase.dismiss(adminId, alertId, "req")).isSameAs(resolved);

        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        then(auditLogs).should().insert(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("RISK_ALERT_DISMISSED");
        assertThat(audit.getValue().entityId()).isEqualTo(alertId);
    }

    @Test
    void dismissingAnAlreadyResolvedAlertIsANoOp() {
        UUID alertId = UUID.randomUUID();
        RiskAlert actioned = alert(alertId, "ACTIONED");
        given(riskAlerts.findById(alertId)).willReturn(Optional.of(actioned));

        assertThat(useCase.dismiss(UUID.randomUUID(), alertId, "req")).isSameAs(actioned);

        then(riskAlerts).should(never()).resolve(any(), any(), any());
        then(auditLogs).should(never()).insert(any());
    }

    @Test
    void freezeFromAlertShouldFreezeTheWalletResolveAndAudit() {
        UUID alertId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        RiskAlert resolved = alert(alertId, "ACTIONED");
        given(riskAlerts.findById(alertId)).willReturn(Optional.of(alert(alertId, "OPEN")));
        given(riskAlerts.resolve(alertId, "ACTIONED", adminId)).willReturn(resolved);

        assertThat(useCase.freezeFromAlert(adminId, alertId, "req")).isSameAs(resolved);

        then(changeWalletStatus)
                .should()
                .execute(eq(adminId), eq(WALLET_ID), eq("FROZEN"), contains("VELOCITY_BURST"), eq("req"));
        ArgumentCaptor<AuditLog> audit = ArgumentCaptor.forClass(AuditLog.class);
        then(auditLogs).should().insert(audit.capture());
        assertThat(audit.getValue().action()).isEqualTo("RISK_ALERT_ACTIONED");
    }

    @Test
    void unknownAlertShouldBeNotFound() {
        UUID alertId = UUID.randomUUID();
        given(riskAlerts.findById(alertId)).willReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.dismiss(UUID.randomUUID(), alertId, "req"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> useCase.freezeFromAlert(UUID.randomUUID(), alertId, "req"))
                .isInstanceOf(ResourceNotFoundException.class);
        then(changeWalletStatus).should(never()).execute(any(), any(), any(), any(), any());
    }

    private static RiskAlert alert(UUID id, String status) {
        return new RiskAlert(
                id,
                USER_ID,
                "user@example.com",
                WALLET_ID,
                TRANSFER_ID,
                "VELOCITY_BURST",
                "MEDIUM",
                "summary",
                status,
                null,
                null,
                OCCURRED_AT);
    }
}
