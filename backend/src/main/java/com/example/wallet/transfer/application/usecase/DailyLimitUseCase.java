package com.example.wallet.transfer.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.shared.application.usecase.JsonText;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.transfer.domain.model.DailyLimitStatus;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DailyLimitUseCase {

    private static final BigDecimal MAX_LIMIT = new BigDecimal("10000000.00");

    private final WalletRepository walletRepository;
    private final AuditLogRepository auditLogRepository;
    private final DailyTransferLimitPolicy policy;

    public DailyLimitUseCase(
            WalletRepository walletRepository, AuditLogRepository auditLogRepository, DailyTransferLimitPolicy policy) {
        this.walletRepository = walletRepository;
        this.auditLogRepository = auditLogRepository;
        this.policy = policy;
    }

    @Transactional(readOnly = true)
    public DailyLimitStatus forUser(UUID userId) {
        Wallet wallet = walletRepository
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        return policy.status(wallet.id());
    }

    /**
     * Sets ({@code newLimit} non-null) or clears ({@code null}) the wallet's own daily limit. Locks the wallet so the
     * change serializes with in-flight transfers.
     */
    @Transactional
    public DailyLimitStatus set(UUID adminUserId, UUID walletId, BigDecimal newLimit, String reason, String requestId) {
        BigDecimal limit = null;
        if (newLimit != null) {
            limit = RequestHashUtil.normalizeMoney(newLimit);
            if (limit.signum() <= 0 || limit.compareTo(MAX_LIMIT) > 0) {
                throw new InvalidInputException("dailyLimit must be between 0.01 and " + MAX_LIMIT.toPlainString());
            }
        }
        walletRepository
                .findByIdForUpdate(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        Optional<BigDecimal> previous = walletRepository.findDailyTransferLimit(walletId);
        walletRepository.updateDailyTransferLimit(walletId, limit);

        String metadata = "{\"from\":" + json(previous.orElse(null)) + ",\"to\":" + json(limit) + ",\"reason\":\""
                + JsonText.escape(reason) + "\"}";
        auditLogRepository.insert(
                new AuditLog(adminUserId, "WALLET_DAILY_LIMIT_CHANGED", "WALLET", walletId, requestId, metadata));
        return policy.status(walletId);
    }

    private static String json(BigDecimal value) {
        return value == null ? "null" : "\"" + value.toPlainString() + "\"";
    }
}
