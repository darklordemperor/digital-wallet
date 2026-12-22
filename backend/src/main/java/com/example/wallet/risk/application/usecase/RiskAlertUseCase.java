package com.example.wallet.risk.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.application.usecase.ChangeWalletStatusUseCase;
import com.example.wallet.risk.application.port.out.RiskAlertRepository;
import com.example.wallet.risk.domain.model.RiskAlert;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.PagedResult;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lightweight fraud & velocity rule evaluator for committed transfers (driven by Kafka) + Admin risk queue resolution.
 */
@Service
public class RiskAlertUseCase {

    private static final BigDecimal HIGH_AMOUNT_THRESHOLD = new BigDecimal("0.80");
    private static final int VELOCITY_BURST_COUNT = 3;
    private static final Duration VELOCITY_WINDOW = Duration.ofSeconds(60);

    private final RiskAlertRepository riskAlertRepository;
    private final ChangeWalletStatusUseCase changeWalletStatusUseCase;
    private final AuditLogRepository auditLogRepository;
    private final WalletRepository walletRepository;
    private final BigDecimal defaultDailyLimit;

    public RiskAlertUseCase(
            RiskAlertRepository riskAlertRepository,
            ChangeWalletStatusUseCase changeWalletStatusUseCase,
            AuditLogRepository auditLogRepository,
            WalletRepository walletRepository,
            @Value("${wallet.transfer.daily-limit:50000.00}") BigDecimal defaultDailyLimit) {
        this.riskAlertRepository = riskAlertRepository;
        this.changeWalletStatusUseCase = changeWalletStatusUseCase;
        this.auditLogRepository = auditLogRepository;
        this.walletRepository = walletRepository;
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
                walletRepository.findDailyTransferLimit(senderWalletId).orElse(defaultDailyLimit);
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

        long recentCount = riskAlertRepository.countTransfersBetween(
                senderWalletId, occurredAt.minus(VELOCITY_WINDOW), occurredAt);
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

    @Transactional(readOnly = true)
    public PagedResult<RiskAlert> list(String status, int page, int size) {
        String normalized =
                (status == null || status.isBlank()) ? null : status.trim().toUpperCase(Locale.ROOT);
        return riskAlertRepository.findByStatus(normalized, page, size);
    }

    @Transactional
    public RiskAlert dismiss(UUID adminUserId, UUID alertId, String requestId) {
        RiskAlert alert = riskAlertRepository
                .findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("RISK_ALERT_NOT_FOUND", "Risk alert not found."));
        if (!"OPEN".equals(alert.status())) {
            return alert;
        }
        RiskAlert resolved = riskAlertRepository.resolve(alertId, "DISMISSED", adminUserId);
        auditLogRepository.insert(
                new AuditLog(adminUserId, "RISK_ALERT_DISMISSED", "RISK_ALERT", alertId, requestId, "{}"));
        return resolved;
    }

    @Transactional
    public RiskAlert freezeFromAlert(UUID adminUserId, UUID alertId, String requestId) {
        RiskAlert alert = riskAlertRepository
                .findById(alertId)
                .orElseThrow(() -> new ResourceNotFoundException("RISK_ALERT_NOT_FOUND", "Risk alert not found."));
        changeWalletStatusUseCase.execute(
                adminUserId, alert.walletId(), "FROZEN", "Frozen via risk alert " + alert.ruleCode(), requestId);
        RiskAlert resolved = riskAlertRepository.resolve(alertId, "ACTIONED", adminUserId);
        auditLogRepository.insert(
                new AuditLog(adminUserId, "RISK_ALERT_ACTIONED", "RISK_ALERT", alertId, requestId, "{}"));
        return resolved;
    }
}
