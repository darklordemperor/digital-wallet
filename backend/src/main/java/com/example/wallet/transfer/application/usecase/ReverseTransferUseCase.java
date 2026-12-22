package com.example.wallet.transfer.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.notification.application.port.out.NotificationRepository;
import com.example.wallet.shared.application.observability.TrackExecutionTime;
import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.application.usecase.JsonText;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import com.example.wallet.transfer.application.port.out.TransferReversalRepository;
import com.example.wallet.transfer.domain.exception.TransferAlreadyReversedException;
import com.example.wallet.transfer.domain.exception.TransferReversalException;
import com.example.wallet.transfer.domain.model.Transfer;
import com.example.wallet.transfer.domain.model.TransferReversal;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Admin reversal of a completed transfer: moves the amount back from the recipient to the sender with compensating
 * ledger rows. Never edits or deletes the original ledger rows. Works on frozen wallets too (the usual reason to
 * reverse is fraud). Fails if the recipient has already spent the money.
 */
@Service
public class ReverseTransferUseCase {

    public static final String NOTIFICATION_TYPE = "TRANSFER_REVERSED";

    private final TransferRepository transferRepository;
    private final TransferReversalRepository reversalRepository;
    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationRepository notificationRepository;
    private final OutboxEventRepository outboxEventRepository;

    public ReverseTransferUseCase(
            TransferRepository transferRepository,
            TransferReversalRepository reversalRepository,
            WalletRepository walletRepository,
            LedgerEntryRepository ledgerEntryRepository,
            AuditLogRepository auditLogRepository,
            NotificationRepository notificationRepository,
            OutboxEventRepository outboxEventRepository) {
        this.transferRepository = transferRepository;
        this.reversalRepository = reversalRepository;
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationRepository = notificationRepository;
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    @TrackExecutionTime("reversal")
    public TransferReversal execute(
            UUID adminUserId, UUID transferId, String rawReason, String idempotencyKey, String requestId) {
        String reason = rawReason.trim();
        String key = idempotencyKey.trim();
        String requestHash = RequestHashUtil.sha256Hex("REVERSAL|" + transferId + "|" + reason);

        Transfer transfer = transferRepository
                .findById(transferId)
                .orElseThrow(() -> new ResourceNotFoundException("TRANSFER_NOT_FOUND", "Transfer not found."));

        // Same lock order as TransferUseCase (ascending wallet id): no deadlock with concurrent transfers.
        List<Wallet> locked =
                walletRepository.findByIdsInOrderForUpdate(transfer.fromWalletId(), transfer.toWalletId());
        Wallet sender = find(locked, transfer.fromWalletId());
        Wallet recipient = find(locked, transfer.toWalletId());

        // Checked under the wallet locks, which every reversal of this transfer must also take.
        Optional<TransferReversal> replay = reversalRepository.findByIdempotencyKey(adminUserId, key);
        if (replay.isPresent()) {
            if (!replay.get().requestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException(key);
            }
            return replay.get();
        }
        if (reversalRepository.findByTransferId(transferId).isPresent() || !"COMPLETED".equals(transfer.status())) {
            throw new TransferAlreadyReversedException();
        }

        BigDecimal amount = transfer.amount();
        if (recipient.balance().compareTo(amount) < 0) {
            throw TransferReversalException.recipientBalanceTooLow();
        }

        Wallet updatedRecipient = walletRepository.updateBalance(
                recipient.id(), recipient.balance().subtract(amount));
        Wallet updatedSender =
                walletRepository.updateBalance(sender.id(), sender.balance().add(amount));
        TransferReversal reversal =
                reversalRepository.insert(transferId, adminUserId, key, requestHash, amount, reason);
        transferRepository.markReversed(transferId);

        ledgerEntryRepository.insert(
                recipient.id(),
                sender.id(),
                "REVERSAL_OUT",
                "DEBIT",
                amount,
                updatedRecipient.balance(),
                "REVERSAL",
                reversal.id());
        ledgerEntryRepository.insert(
                sender.id(),
                recipient.id(),
                "REVERSAL_IN",
                "CREDIT",
                amount,
                updatedSender.balance(),
                "REVERSAL",
                reversal.id());

        String metadata = "{\"reversalId\":\"" + reversal.id() + "\",\"amount\":\"" + amount.toPlainString()
                + "\",\"fromWalletId\":\"" + recipient.id() + "\",\"toWalletId\":\"" + sender.id()
                + "\",\"reason\":\"" + JsonText.escape(reason) + "\"}";
        auditLogRepository.insert(
                new AuditLog(adminUserId, "TRANSFER_REVERSED", "TRANSFER", transferId, requestId, metadata));

        String outboxPayload = "{\"reversalId\":\"" + reversal.id()
                + "\",\"transferId\":\"" + transferId
                + "\",\"fromWalletId\":\"" + sender.id()
                + "\",\"toWalletId\":\"" + recipient.id()
                + "\",\"amount\":\"" + amount.toPlainString()
                + "\",\"originalTransferAt\":\"" + transfer.createdAt() + "\"}";
        outboxEventRepository.insert("REVERSAL", reversal.id(), "wallet.transfer.reversed", outboxPayload);

        String amountText = amount.toPlainString() + " THB";
        notificationRepository.insertIfAbsent(
                sender.userId(),
                NOTIFICATION_TYPE,
                "Transfer reversed",
                amountText + " was returned to your wallet by support.",
                reversal.id());
        notificationRepository.insertIfAbsent(
                recipient.userId(),
                NOTIFICATION_TYPE,
                "Transfer reversed",
                amountText + " was taken back from your wallet by support.",
                reversal.id());
        return reversal;
    }

    private static Wallet find(List<Wallet> wallets, UUID id) {
        return wallets.stream()
                .filter(w -> w.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
    }
}
