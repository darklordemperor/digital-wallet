package com.example.wallet.payment.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.ledger.api.WalletFrozenException;
import com.example.wallet.payment.application.port.out.TopupRepository;
import com.example.wallet.payment.domain.model.Topup;
import com.example.wallet.shared.application.observability.TrackExecutionTime;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TopupUseCase {

    private final WalletAccounts walletAccounts;
    private final TopupRepository topupRepository;
    private final LedgerPosting ledgerPosting;
    private final AuditLogRepository auditLogRepository;
    private final WalletMetrics walletMetrics;

    public TopupUseCase(
            WalletAccounts walletAccounts,
            TopupRepository topupRepository,
            LedgerPosting ledgerPosting,
            AuditLogRepository auditLogRepository,
            WalletMetrics walletMetrics) {
        this.walletAccounts = walletAccounts;
        this.topupRepository = topupRepository;
        this.ledgerPosting = ledgerPosting;
        this.auditLogRepository = auditLogRepository;
        this.walletMetrics = walletMetrics;
    }

    @Transactional
    @TrackExecutionTime("topup")
    public TopupResult execute(UUID userId, String idempotencyKey, BigDecimal rawAmount, String requestId) {
        BigDecimal amount = RequestHashUtil.normalizeMoney(rawAmount);
        String trimmedKey = idempotencyKey.trim();
        String requestHash = RequestHashUtil.sha256Hex("TOPUP|" + amount.toPlainString());

        Wallet wallet = walletAccounts
                .lockByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));

        Optional<Topup> existing = topupRepository.findByWalletIdAndIdempotencyKey(wallet.id(), trimmedKey);
        if (existing.isPresent()) {
            Topup previous = existing.get();
            if (!previous.requestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException(trimmedKey);
            }
            BigDecimal balanceAfter = ledgerPosting
                    .findBalanceAfterTopup(previous.id(), wallet.id())
                    .orElse(wallet.balance());
            return new TopupResult(
                    previous.id(),
                    previous.walletId(),
                    previous.amount(),
                    balanceAfter,
                    previous.status(),
                    previous.createdAt());
        }

        if (!"ACTIVE".equals(wallet.status())) {
            throw new WalletFrozenException();
        }

        Topup topup = topupRepository.insert(wallet.id(), trimmedKey, requestHash, amount);
        Wallet updatedWallet = ledgerPosting.postTopup(wallet, amount, topup.id());

        String metadataJson = "{\"walletId\":\"" + wallet.id()
                + "\",\"amount\":\"" + amount.toPlainString()
                + "\",\"balanceAfter\":\"" + updatedWallet.balance().toPlainString() + "\"}";
        auditLogRepository.insert(
                new AuditLog(userId, "TOPUP_COMPLETED", "TOPUP", topup.id(), requestId, metadataJson));
        walletMetrics.topupCompleted(amount);

        return new TopupResult(
                topup.id(),
                topup.walletId(),
                topup.amount(),
                updatedWallet.balance(),
                topup.status(),
                topup.createdAt());
    }
}
