package com.example.wallet.interbank.application.usecase;

import com.example.wallet.audit.api.AuditLog;
import com.example.wallet.audit.api.AuditTrail;
import com.example.wallet.interbank.application.port.out.BankTransferRepository;
import com.example.wallet.interbank.application.port.out.BankTransferRepository.NewBankTransfer;
import com.example.wallet.interbank.application.port.out.OtherBank;
import com.example.wallet.interbank.domain.exception.BankTransfersUnavailableException;
import com.example.wallet.interbank.domain.model.BankTransfer;
import com.example.wallet.ledger.api.InsufficientBalanceException;
import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletAccounts;
import com.example.wallet.ledger.api.WalletFrozenException;
import com.example.wallet.recipient.api.RecipientRef;
import com.example.wallet.shared.application.port.out.PersonalDataCipher;
import com.example.wallet.shared.application.usecase.RequestHashUtil;
import com.example.wallet.shared.domain.exception.DomainException;
import com.example.wallet.shared.domain.exception.IdempotencyKeyConflictException;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.transfer.api.TransferConfirmation;
import com.example.wallet.transfer.api.TransferConfirmation.OtpRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * First step of a transfer to another bank: the money leaves the wallet, and the order is written down in the same
 * transaction. The other bank is not called here. If it were, a crash between the call and the commit would lose the
 * money or pay it twice. {@link SettleBankTransfersUseCase} does the rest.
 */
@Service
public class CreateBankTransferUseCase {

    static final String BANK_CODE = "999";
    private static final int RECENT = 20;

    private final OtherBank otherBank;
    private final BankTransferRepository repository;
    private final WalletAccounts walletAccounts;
    private final LedgerPosting ledgerPosting;
    private final TransferConfirmation confirmation;
    private final AuditTrail auditTrail;
    private final PersonalDataCipher cipher;

    public CreateBankTransferUseCase(
            OtherBank otherBank,
            BankTransferRepository repository,
            WalletAccounts walletAccounts,
            LedgerPosting ledgerPosting,
            TransferConfirmation confirmation,
            AuditTrail auditTrail,
            PersonalDataCipher cipher) {
        this.otherBank = otherBank;
        this.repository = repository;
        this.walletAccounts = walletAccounts;
        this.ledgerPosting = ledgerPosting;
        this.confirmation = confirmation;
        this.auditTrail = auditTrail;
        this.cipher = cipher;
    }

    public record Command(
            String idempotencyKey,
            String accountNumber,
            BigDecimal amount,
            String note,
            String otp,
            UUID otpChallengeId,
            String requestId) {}

    @Transactional
    public OtpRequest requestOtp(UUID userId, String rawAccountNumber, BigDecimal amount) {
        requireConfigured();
        RecipientRef account = account(rawAccountNumber);
        return confirmation.requestFor(userId, account, display(account), amount);
    }

    /** All refusals come before the first change, so nothing has to roll back, and a wrong code stays counted. */
    @Transactional(noRollbackFor = DomainException.class)
    public BankTransfer create(UUID userId, Command command) {
        requireConfigured();
        RecipientRef account = account(command.accountNumber());
        BigDecimal amount = RequestHashUtil.normalizeMoney(command.amount());
        String note = command.note() == null || command.note().isBlank()
                ? null
                : command.note().trim();
        String key = command.idempotencyKey().trim();
        String requestHash = cipher.index(RequestHashUtil.sha256Hex("BANK_TRANSFER|" + account.canonical() + "|"
                + amount.toPlainString() + "|" + (note == null ? "" : note)));

        Wallet wallet = walletAccounts
                .lockByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        Optional<BankTransfer> existing = repository.findByIdempotencyKey(wallet.id(), key);
        if (existing.isPresent()) {
            if (!existing.get().requestHash().equals(requestHash)) {
                throw new IdempotencyKeyConflictException(key);
            }
            return existing.get();
        }
        if (!"ACTIVE".equals(wallet.status())) {
            throw new WalletFrozenException();
        }
        if (wallet.balance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException();
        }
        confirmation.authorizeOutgoing(userId, wallet.id(), account, amount, command.otpChallengeId(), command.otp());

        BankTransfer transfer = repository.insert(new NewBankTransfer(
                wallet.id(), userId, key, requestHash, account.value(), display(account), amount, note));
        ledgerPosting.postBankOut(wallet, amount, transfer.id());
        auditTrail.record(new AuditLog(
                userId,
                "BANK_TRANSFER_CREATED",
                "BANK_TRANSFER",
                transfer.id(),
                command.requestId(),
                "{\"amount\":\"" + amount.toPlainString() + "\"}"));
        return transfer;
    }

    @Transactional(readOnly = true)
    public List<BankTransfer> findRecent(UUID userId) {
        return repository.findRecent(userId, RECENT);
    }

    @Transactional(readOnly = true)
    public BankTransfer get(UUID userId, UUID id) {
        return repository
                .findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("TRANSFER_NOT_FOUND", "Transfer not found."));
    }

    private void requireConfigured() {
        if (!otherBank.configured()) {
            throw new BankTransfersUnavailableException();
        }
    }

    private static RecipientRef account(String raw) {
        String digits = raw.replaceAll("[\\s-]", "");
        if (!digits.matches("\\d{10}")) {
            throw new InvalidInputException("accountNumber must have 10 digits");
        }
        return new RecipientRef(RecipientRef.Type.BANK_ACCOUNT, BANK_CODE, digits);
    }

    private static String display(RecipientRef account) {
        return "Other Bank " + account.maskedValue();
    }
}
