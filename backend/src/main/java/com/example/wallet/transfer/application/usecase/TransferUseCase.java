package com.example.wallet.transfer.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.identity.api.UserAccount;
import com.example.wallet.identity.api.UserDirectory;
import com.example.wallet.ledger.api.InsufficientBalanceException;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.ledger.api.WalletFrozenException;
import com.example.wallet.recipient.api.RecipientDirectory;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.recipient.api.ResolvedRecipient;
import com.example.wallet.recipient.api.SelfTransferNotAllowedException;
import com.example.wallet.shared.application.observability.TrackExecutionTime;
import com.example.wallet.shared.application.port.out.OutboxEventRepository;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.NameMasking;
import com.example.wallet.transfer.api.TransferExecution;
import com.example.wallet.transfer.api.TransferResult;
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
public class TransferUseCase implements TransferExecution {

    private static final String OUTBOX_EVENT_TYPE = "wallet.transfer.completed";

    private final UserDirectory userDirectory;
    private final WalletAccounts walletAccounts;
    private final TransferRepository transferRepository;
    private final LedgerPosting ledgerPosting;
    private final AuditTrail auditTrail;
    private final OutboxEventRepository outboxEventRepository;
    private final WalletMetrics walletMetrics;
    private final DailyTransferLimitPolicy dailyTransferLimitPolicy;
    private final RecipientDirectory recipientDirectory;
    private final TransferOtpService transferOtpService;
    private final PersonalDataCipher personalDataCipher;

    public TransferUseCase(
            UserDirectory userDirectory,
            WalletAccounts walletAccounts,
            TransferRepository transferRepository,
            LedgerPosting ledgerPosting,
            AuditTrail auditTrail,
            OutboxEventRepository outboxEventRepository,
            WalletMetrics walletMetrics,
            DailyTransferLimitPolicy dailyTransferLimitPolicy,
            RecipientDirectory recipientDirectory,
            TransferOtpService transferOtpService,
            PersonalDataCipher personalDataCipher) {
        this.personalDataCipher = personalDataCipher;
        this.transferOtpService = transferOtpService;
        this.dailyTransferLimitPolicy = dailyTransferLimitPolicy;
        this.recipientDirectory = recipientDirectory;
        this.userDirectory = userDirectory;
        this.walletAccounts = walletAccounts;
        this.transferRepository = transferRepository;
        this.ledgerPosting = ledgerPosting;
        this.auditTrail = auditTrail;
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
    @Override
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
        // Keyed, because the amount and note are readable in the same row: a plain hash would give the number away.
        String requestHash = personalDataCipher.index(RequestHashUtil.sha256Hex(
                "TRANSFER|" + recipientKey + "|" + amount.toPlainString() + "|" + canonicalNote));

        UserAccount senderUser = userDirectory
                .findById(senderUserId)
                .orElseThrow(() -> new ResourceNotFoundException("USER_NOT_FOUND", "Sender user not found."));

        ResolvedRecipient resolved = recipientDirectory.resolve(recipient);
        UserAccount recipientUser = resolved.user();

        if (senderUser.id().equals(recipientUser.id())) {
            throw new SelfTransferNotAllowedException();
        }

        Wallet senderWalletRef = walletAccounts
                .findByUserId(senderUser.id())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Sender wallet not found."));

        // Lock both wallets in ascending UUID order inside PostgreSQL to prevent deadlocks
        List<Wallet> lockedWallets = walletAccounts.lockPair(senderWalletRef.id(), resolved.walletId());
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
            BigDecimal balanceAfter = ledgerPosting
                    .findBalanceAfterTransfer(previous.id(), senderWallet.id())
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

        Transfer transfer = transferRepository.insert(
                senderWallet.id(),
                recipientWallet.id(),
                trimmedKey,
                requestHash,
                amount,
                normalizedNote,
                resolved.display(),
                recipient);

        Wallet updatedSender = ledgerPosting
                .postTransfer(senderWallet, recipientWallet, amount, transfer.id())
                .from();

        // Risk rules run asynchronously in RiskAlertConsumer (wallet.transfer.completed), off the money hot path.

        String auditMetadata = "{"
                + "\"fromWalletId\":\"" + senderWallet.id() + "\","
                + "\"toWalletId\":\"" + recipientWallet.id() + "\","
                + "\"amount\":\"" + amount.toPlainString() + "\","
                + "\"senderBalanceAfter\":\"" + updatedSender.balance().toPlainString() + "\""
                + "}";
        auditTrail.record(new AuditLog(
                senderUser.id(), "TRANSFER_COMPLETED", "TRANSFER", transfer.id(), requestId, auditMetadata));

        String outboxPayload = "{"
                + "\"transferId\":\"" + transfer.id() + "\","
                + "\"fromWalletId\":\"" + senderWallet.id() + "\","
                + "\"toWalletId\":\"" + recipientWallet.id() + "\","
                + "\"fromUserId\":\"" + senderUser.id() + "\","
                + "\"toUserId\":\"" + recipientUser.id() + "\","
                + "\"senderEmail\":\"" + escapeJson(senderUser.email()) + "\","
                + "\"senderName\":\"" + escapeJson(senderUser.fullName()) + "\","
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
