package com.example.wallet.payment.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.exception.WalletFrozenException;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import com.example.wallet.ledger.domain.model.Wallet;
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

    private final WalletRepository walletRepository;
    private final TopupRepository topupRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AuditLogRepository auditLogRepository;
    private final WalletMetrics walletMetrics;

    public TopupUseCase(
            WalletRepository walletRepository,
            TopupRepository topupRepository,
            LedgerEntryRepository ledgerEntryRepository,
            AuditLogRepository auditLogRepository,
            WalletMetrics walletMetrics) {
        this.walletRepository = walletRepository;
        this.topupRepository = topupRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.auditLogRepository = auditLogRepository;
        this.walletMetrics = walletMetrics;
    }

    @Transactional
    @TrackExecutionTime("topup")
    public TopupResult execute(UUID userId, String idempotencyKey, BigDecimal rawAmount, String requestId) {
        BigDecimal amount = RequestHashUtil.normalizeMoney(rawAmount);
        String trimmedKey = idempotencyKey.trim();
        String requestHash = RequestHashUtil.sha256Hex("TOPUP|" + amount.toPlainString());

        Wallet wallet = walletRepository
                .findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));

        Optional<Topup> existing = topupRepository.findByWalletIdAndIdempotencyKey(wallet.id(), trimmedKey);
        if (existing.isPresent()) {
            Topup previous = existing.get();
            if (!previous.requestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException(trimmedKey);
            }
            BigDecimal balanceAfter = ledgerEntryRepository
                    .findByReferenceAndWalletId("TOPUP", previous.id(), wallet.id())
                    .map(LedgerEntry::balanceAfter)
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

        BigDecimal newBalance = wallet.balance().add(amount);
        Wallet updatedWallet = walletRepository.updateBalance(wallet.id(), newBalance);

        Topup topup = topupRepository.insert(wallet.id(), trimmedKey, requestHash, amount);

        ledgerEntryRepository.insert(
                wallet.id(), null, "TOPUP", "CREDIT", amount, updatedWallet.balance(), "TOPUP", topup.id());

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
