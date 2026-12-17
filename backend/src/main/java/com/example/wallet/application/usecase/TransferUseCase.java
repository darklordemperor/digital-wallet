package com.example.wallet.application.usecase;

import com.example.wallet.application.port.out.AuditLogRepository;
import com.example.wallet.application.port.out.LedgerEntryRepository;
import com.example.wallet.application.port.out.OutboxEventRepository;
import com.example.wallet.application.port.out.TransferRepository;
import com.example.wallet.application.port.out.UserRepository;
import com.example.wallet.application.port.out.WalletRepository;
import com.example.wallet.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.domain.exception.InsufficientBalanceException;
import com.example.wallet.domain.exception.ResourceNotFoundException;
import com.example.wallet.domain.exception.SelfTransferNotAllowedException;
import com.example.wallet.domain.exception.WalletFrozenException;
import com.example.wallet.domain.model.AuditLog;
import com.example.wallet.domain.model.LedgerEntry;
import com.example.wallet.domain.model.Transfer;
import com.example.wallet.domain.model.User;
import com.example.wallet.domain.model.Wallet;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TransferUseCase {

    private static final String OUTBOX_EVENT_TYPE = "wallet.transfer.completed";

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final TransferRepository transferRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AuditLogRepository auditLogRepository;
    private final OutboxEventRepository outboxEventRepository;

    public TransferUseCase(
            UserRepository userRepository,
            WalletRepository walletRepository,
            TransferRepository transferRepository,
            LedgerEntryRepository ledgerEntryRepository,
            AuditLogRepository auditLogRepository,
            OutboxEventRepository outboxEventRepository) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transferRepository = transferRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.auditLogRepository = auditLogRepository;
        this.outboxEventRepository = outboxEventRepository;
    }

    @Transactional
    public TransferResult execute(
            UUID senderUserId,
            String idempotencyKey,
            String recipientEmail,
            BigDecimal rawAmount,
            String rawNote,
            String requestId) {
        String normalizedRecipientEmail = recipientEmail.trim().toLowerCase(Locale.ROOT);
        BigDecimal amount = RequestHashUtil.normalizeMoney(rawAmount);
        String trimmedKey = idempotencyKey.trim();
        String normalizedNote = (rawNote != null && !rawNote.isBlank()) ? rawNote.trim() : null;
        String canonicalNote = normalizedNote != null ? normalizedNote : "";
        String requestHash = RequestHashUtil.sha256Hex(
                "TRANSFER|" + normalizedRecipientEmail + "|" + amount.toPlainString() + "|" + canonicalNote);

        User senderUser = userRepository
                .findById(senderUserId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Sender user not found."));

        User recipientUser = userRepository
                .findByEmail(normalizedRecipientEmail)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "RECIPIENT_NOT_FOUND", "Recipient '" + normalizedRecipientEmail + "' was not found."));

        if (senderUser.id().equals(recipientUser.id())) {
            throw new SelfTransferNotAllowedException();
        }

        Wallet senderWalletRef = walletRepository
                .findByUserId(senderUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Sender wallet not found."));
        Wallet recipientWalletRef = walletRepository
                .findByUserId(recipientUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Recipient wallet not found."));

        // Lock both wallets in ascending UUID order inside PostgreSQL to prevent deadlocks
        List<Wallet> lockedWallets =
                walletRepository.findByIdsInOrderForUpdate(senderWalletRef.id(), recipientWalletRef.id());
        Wallet senderWallet = findWalletById(lockedWallets, senderWalletRef.id());
        Wallet recipientWallet = findWalletById(lockedWallets, recipientWalletRef.id());

        // Check idempotency after acquiring locks
        Optional<Transfer> existing =
                transferRepository.findByFromWalletIdAndIdempotencyKey(senderWallet.id(), trimmedKey);
        if (existing.isPresent()) {
            Transfer previous = existing.get();
            if (!previous.requestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException(trimmedKey);
            }
            BigDecimal balanceAfter = ledgerEntryRepository
                    .findByReferenceAndWalletId("TRANSFER", previous.id(), senderWallet.id())
                    .map(LedgerEntry::balanceAfter)
                    .orElse(senderWallet.balance());
            return new TransferResult(
                    previous.id(),
                    previous.fromWalletId(),
                    previous.toWalletId(),
                    normalizedRecipientEmail,
                    previous.amount(),
                    balanceAfter,
                    previous.note(),
                    previous.status(),
                    previous.createdAt());
        }

        if (!"ACTIVE".equals(senderWallet.status()) || !"ACTIVE".equals(recipientWallet.status())) {
            throw new WalletFrozenException();
        }

        if (senderWallet.balance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException();
        }

        Wallet updatedSender = walletRepository.updateBalance(
                senderWallet.id(), senderWallet.balance().subtract(amount));
        Wallet updatedRecipient = walletRepository.updateBalance(
                recipientWallet.id(), recipientWallet.balance().add(amount));

        Transfer transfer = transferRepository.insert(
                senderWallet.id(), recipientWallet.id(), trimmedKey, requestHash, amount, normalizedNote);

        ledgerEntryRepository.insert(
                senderWallet.id(),
                recipientWallet.id(),
                "TRANSFER_OUT",
                "DEBIT",
                amount,
                updatedSender.balance(),
                "TRANSFER",
                transfer.id());

        ledgerEntryRepository.insert(
                recipientWallet.id(),
                senderWallet.id(),
                "TRANSFER_IN",
                "CREDIT",
                amount,
                updatedRecipient.balance(),
                "TRANSFER",
                transfer.id());

        String auditMetadata = "{"
                + "\"fromWalletId\":\"" + senderWallet.id() + "\","
                + "\"toWalletId\":\"" + recipientWallet.id() + "\","
                + "\"amount\":\"" + amount.toPlainString() + "\","
                + "\"senderBalanceAfter\":\"" + updatedSender.balance().toPlainString() + "\""
                + "}";
        auditLogRepository.insert(new AuditLog(
                senderUser.id(), "TRANSFER_COMPLETED", "TRANSFER", transfer.id(), requestId, auditMetadata));

        String outboxPayload = "{"
                + "\"transferId\":\"" + transfer.id() + "\","
                + "\"fromWalletId\":\"" + senderWallet.id() + "\","
                + "\"toWalletId\":\"" + recipientWallet.id() + "\","
                + "\"fromUserId\":\"" + senderUser.id() + "\","
                + "\"toUserId\":\"" + recipientUser.id() + "\","
                + "\"senderEmail\":\"" + escapeJson(senderUser.email()) + "\","
                + "\"recipientEmail\":\"" + escapeJson(recipientUser.email()) + "\","
                + "\"amount\":\"" + amount.toPlainString() + "\","
                + "\"currency\":\"" + updatedSender.currency() + "\","
                + "\"occurredAt\":\"" + transfer.createdAt() + "\""
                + "}";
        outboxEventRepository.insert("TRANSFER", transfer.id(), OUTBOX_EVENT_TYPE, outboxPayload);

        return new TransferResult(
                transfer.id(),
                transfer.fromWalletId(),
                transfer.toWalletId(),
                recipientUser.email(),
                transfer.amount(),
                updatedSender.balance(),
                transfer.note(),
                transfer.status(),
                transfer.createdAt());
    }

    private Wallet findWalletById(List<Wallet> wallets, UUID targetId) {
        return wallets.stream()
                .filter(w -> w.id().equals(targetId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
