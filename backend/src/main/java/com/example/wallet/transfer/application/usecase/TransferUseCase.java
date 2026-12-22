package com.example.wallet.transfer.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.exception.InsufficientBalanceException;
import com.example.wallet.ledger.domain.exception.WalletFrozenException;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.recipient.application.usecase.RecipientDirectory;
import com.example.wallet.recipient.application.usecase.ResolvedRecipient;
import com.example.wallet.recipient.domain.exception.SelfTransferNotAllowedException;
import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.shared.application.observability.TrackExecutionTime;
import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.NameMasking;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import com.example.wallet.transfer.domain.exception.TransferOtpException;
import com.example.wallet.transfer.domain.model.Transfer;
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
    private final WalletMetrics walletMetrics;
    private final DailyTransferLimitPolicy dailyTransferLimitPolicy;
    private final RecipientDirectory recipientDirectory;
    private final TransferOtpService transferOtpService;

    public TransferUseCase(
            UserRepository userRepository,
            WalletRepository walletRepository,
            TransferRepository transferRepository,
            LedgerEntryRepository ledgerEntryRepository,
            AuditLogRepository auditLogRepository,
            OutboxEventRepository outboxEventRepository,
            WalletMetrics walletMetrics,
            DailyTransferLimitPolicy dailyTransferLimitPolicy,
            RecipientDirectory recipientDirectory,
            TransferOtpService transferOtpService) {
        this.transferOtpService = transferOtpService;
        this.dailyTransferLimitPolicy = dailyTransferLimitPolicy;
        this.recipientDirectory = recipientDirectory;
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.transferRepository = transferRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.auditLogRepository = auditLogRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.walletMetrics = walletMetrics;
    }

    /** Transfer addressed by the recipient's email (kept for API compatibility and scheduled transfers). */
    @Transactional(noRollbackFor = TransferOtpException.class)
    @TrackExecutionTime("transfer")
    public TransferResult execute(
            UUID senderUserId,
            String idempotencyKey,
            String recipientEmail,
            BigDecimal rawAmount,
            String rawNote,
            String requestId) {
        return execute(
                senderUserId,
                idempotencyKey,
                RecipientRef.email(recipientEmail.trim().toLowerCase(Locale.ROOT)),
                rawAmount,
                rawNote,
                requestId);
    }

    /** Server-initiated transfer (scheduled runs): no step-up code is asked for. */
    @Transactional(noRollbackFor = TransferOtpException.class)
    @TrackExecutionTime("transfer")
    public TransferResult execute(
            UUID senderUserId,
            String idempotencyKey,
            RecipientRef recipient,
            BigDecimal rawAmount,
            String rawNote,
            String requestId) {
        return execute(senderUserId, idempotencyKey, recipient, rawAmount, rawNote, requestId, null, null, false);
    }

    /**
     * Transfer addressed by email, PromptPay phone or bank account. {@code recipient} must already be normalized
     * ({@link RecipientDirectory#normalize}). With {@code userInitiated}, a one-time code is required
     * ({@link TransferOtpService}); it is checked inside this transaction, after the idempotency replay check and
     * before money moves, so a replayed request needs no fresh code. A wrong code is committed as a failed attempt.
     */
    @Transactional(noRollbackFor = TransferOtpException.class)
    @TrackExecutionTime("transfer")
    public TransferResult execute(
            UUID senderUserId,
            String idempotencyKey,
            RecipientRef recipient,
            BigDecimal rawAmount,
            String rawNote,
            String requestId,
            String otp,
            UUID otpChallengeId,
            boolean userInitiated) {
        BigDecimal amount = RequestHashUtil.normalizeMoney(rawAmount);
        String trimmedKey = idempotencyKey.trim();
        String normalizedNote = (rawNote != null && !rawNote.isBlank()) ? rawNote.trim() : null;
        String canonicalNote = normalizedNote != null ? normalizedNote : "";
        // Email keeps its original hash format so keys used before alias support still replay correctly.
        String recipientKey = recipient.type() == RecipientRef.Type.EMAIL ? recipient.value() : recipient.canonical();
        String requestHash = RequestHashUtil.sha256Hex(
                "TRANSFER|" + recipientKey + "|" + amount.toPlainString() + "|" + canonicalNote);

        User senderUser = userRepository
                .findById(senderUserId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Sender user not found."));

        ResolvedRecipient resolved = recipientDirectory.resolve(recipient);
        User recipientUser = resolved.user();

        if (senderUser.id().equals(recipientUser.id())) {
            throw new SelfTransferNotAllowedException();
        }

        Wallet senderWalletRef = walletRepository
                .findByUserId(senderUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Sender wallet not found."));

        // Lock both wallets in ascending UUID order inside PostgreSQL to prevent deadlocks
        List<Wallet> lockedWallets =
                walletRepository.findByIdsInOrderForUpdate(senderWalletRef.id(), resolved.walletId());
        Wallet senderWallet = findWalletById(lockedWallets, senderWalletRef.id());
        Wallet recipientWallet = findWalletById(lockedWallets, resolved.walletId());
        // Addressed by alias: the sender sees a masked name and number, never the recipient's email.
        String recipientEmailForSender = resolved.display() == null ? recipientUser.email() : null;
        String recipientName = NameMasking.mask(recipientUser.fullName());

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
                    recipientEmailForSender,
                    recipientName,
                    resolved.display(),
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

        // Sender wallet is locked above, so concurrent transfers see each other's amounts in the daily sum.
        dailyTransferLimitPolicy.check(senderWallet.id(), amount);
        if (userInitiated) {
            transferOtpService.authorize(senderUser.id(), recipient, amount, otpChallengeId, otp);
        }

        Wallet updatedSender = walletRepository.updateBalance(
                senderWallet.id(), senderWallet.balance().subtract(amount));
        Wallet updatedRecipient = walletRepository.updateBalance(
                recipientWallet.id(), recipientWallet.balance().add(amount));

        Transfer transfer = transferRepository.insert(
                senderWallet.id(),
                recipientWallet.id(),
                trimmedKey,
                requestHash,
                amount,
                normalizedNote,
                resolved.display(),
                recipient);

        // Risk rules run asynchronously in RiskAlertConsumer (wallet.transfer.completed), off the money hot path.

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
        walletMetrics.transferCompleted(amount);

        return new TransferResult(
                transfer.id(),
                transfer.fromWalletId(),
                transfer.toWalletId(),
                recipientEmailForSender,
                recipientName,
                resolved.display(),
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
