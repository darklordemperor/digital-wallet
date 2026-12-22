package com.example.wallet.risk.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.ledger.api.WalletStatusControl;
import com.example.wallet.risk.api.RiskAlert;
import com.example.wallet.risk.api.RiskAlerts;
import com.example.wallet.risk.application.port.out.RiskAlertRepository;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.PagedResult;
import com.example.wallet.transfer.api.TransferActivity;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lightweight fraud & velocity rule evaluator for committed transfers (driven by Kafka) + Admin risk queue resolution.
 */
@Service
public class RiskAlertUseCase implements RiskAlerts {

    private static final BigDecimal HIGH_AMOUNT_THRESHOLD = new BigDecimal("0.80");
    private static final int VELOCITY_BURST_COUNT = 3;
    private static final Duration VELOCITY_WINDOW = Duration.ofSeconds(60);

    private final RiskAlertRepository riskAlertRepository;
    private final WalletStatusControl walletStatusControl;
    private final AuditTrail auditTrail;
    private final WalletAccounts walletAccounts;
    private final TransferActivity transferActivity;
    private final UserDirectory userDirectory;
    private final BigDecimal defaultDailyLimit;

    public RiskAlertUseCase(
            RiskAlertRepository riskAlertRepository,
            WalletStatusControl walletStatusControl,
            AuditTrail auditTrail,
            WalletAccounts walletAccounts,
            TransferActivity transferActivity,
            UserDirectory userDirectory,
            @Value("${wallet.transfer.daily-limit:50000.00}") BigDecimal defaultDailyLimit) {
        this.riskAlertRepository = riskAlertRepository;
        this.walletStatusControl = walletStatusControl;
        this.auditTrail = auditTrail;
        this.walletAccounts = walletAccounts;
        this.transferActivity = transferActivity;
        this.userDirectory = userDirectory;
        this.defaultDailyLimit = defaultDailyLimit;
    }

    /**
     * Evaluates the risk rules for one committed transfer. Called by the {@code wallet.transfer.completed} Kafka
     * consumer (deduplicated by event id), so it never slows down or rolls back the transfer itself. The velocity
     * window is anchored on the transfer time, not on "now", so consumer lag or a replay gives the same result.
     */
    @Transactional
    public void evaluateTransfer(
            UUID senderUserId, UUID senderWalletId, UUID transferId, BigDecimal amount, Instant occurredAt) {
        BigDecimal effectiveLimit =
                walletAccounts.findDailyTransferLimit(senderWalletId).orElse(defaultDailyLimit);
        BigDecimal highThreshold = effectiveLimit.multiply(HIGH_AMOUNT_THRESHOLD);
        if (amount.compareTo(highThreshold) >= 0) {
            riskAlertRepository.insert(
                    senderUserId,
                    senderWalletId,
                    transferId,
                    "HIGH_AMOUNT_RATIO",
                    "HIGH",
                    "Single transfer of " + amount.toPlainString() + " THB is >= 80% of daily limit ("
                            + effectiveLimit.toPlainString() + " THB).");
        }

        long recentCount =
                transferActivity.countSentBetween(senderWalletId, occurredAt.minus(VELOCITY_WINDOW), occurredAt);
        if (recentCount >= VELOCITY_BURST_COUNT) {
            riskAlertRepository.insert(
                    senderUserId,
                    senderWalletId,
                    transferId,
                    "VELOCITY_BURST",
                    "MEDIUM",
                    recentCount + " outgoing transfers within 60 seconds.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<RiskAlert> list(String status, int page, int size) {
        String normalized =
                (status == null || status.isBlank()) ? null : status.trim().toUpperCase(Locale.ROOT);
        PagedResult<RiskAlert> alerts = riskAlertRepository.findByStatus(normalized, page, size);
        return new PagedResult<>(
                withEmails(alerts.items()), alerts.page(), alerts.size(), alerts.totalElements(), alerts.totalPages());
    }

    private List<RiskAlert> withEmails(List<RiskAlert> alerts) {
        Map<UUID, UserAccount> users = userDirectory.findByIds(
                alerts.stream().map(RiskAlert::userId).distinct().toList());
        return alerts.stream()
                .map(alert -> alert.withUserEmail(users.get(alert.userId()).email()))
                .toList();
    }

    private RiskAlert withEmail(RiskAlert alert) {
        return withEmails(List.of(alert)).getFirst();
    }

    @Override
    @Transactional
    public RiskAlert dismiss(UUID adminUserId, UUID alertId, String requestId) {
        RiskAlert alert = riskAlertRepository
                .findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("RISK_ALERT_NOT_FOUND", "Risk alert not found."));
        if (!"OPEN".equals(alert.status())) {
            return withEmail(alert);
        }
        RiskAlert resolved = riskAlertRepository.resolve(alertId, "DISMISSED", adminUserId);
        auditTrail.record(new AuditLog(adminUserId, "RISK_ALERT_DISMISSED", "RISK_ALERT", alertId, requestId, "{}"));
        return withEmail(resolved);
    }

    @Override
    @Transactional
    public RiskAlert freezeFromAlert(UUID adminUserId, UUID alertId, String requestId) {
        RiskAlert alert = riskAlertRepository
                .findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("RISK_ALERT_NOT_FOUND", "Risk alert not found."));
        walletStatusControl.changeStatus(
                adminUserId, alert.walletId(), "FROZEN", "Frozen via risk alert " + alert.ruleCode(), requestId);
        RiskAlert resolved = riskAlertRepository.resolve(alertId, "ACTIONED", adminUserId);
        auditTrail.record(new AuditLog(adminUserId, "RISK_ALERT_ACTIONED", "RISK_ALERT", alertId, requestId, "{}"));
        return withEmail(resolved);
    }
}
