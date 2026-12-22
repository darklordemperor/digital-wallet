package com.example.wallet.recipient.application.usecase;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.recipient.application.port.out.PaymentAliasRepository;
import com.example.wallet.recipient.domain.exception.InvalidRecipientException;
import com.example.wallet.recipient.domain.exception.RecipientLimitException;
import com.example.wallet.recipient.domain.model.PaymentAlias;
import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.shared.application.usecase.JsonText;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Links phone numbers and bank accounts to the caller's wallet. This is a mock of PromptPay registration: ownership
 * of the number is not verified (no OTP, no bank check), first come first served.
 */
@Service
public class ManagePaymentAliasesUseCase {

    public static final int MAX_ALIASES_PER_WALLET = 5;

    private final PaymentAliasRepository paymentAliasRepository;
    private final WalletRepository walletRepository;
    private final AuditLogRepository auditLogRepository;
    private final RecipientDirectory recipientDirectory;

    public ManagePaymentAliasesUseCase(
            PaymentAliasRepository paymentAliasRepository,
            WalletRepository walletRepository,
            AuditLogRepository auditLogRepository,
            RecipientDirectory recipientDirectory) {
        this.paymentAliasRepository = paymentAliasRepository;
        this.walletRepository = walletRepository;
        this.auditLogRepository = auditLogRepository;
        this.recipientDirectory = recipientDirectory;
    }

    @Transactional(readOnly = true)
    public List<PaymentAlias> list(UUID userId) {
        return paymentAliasRepository.findByWallet(wallet(userId).id());
    }

    @Transactional
    public PaymentAlias link(UUID userId, RecipientRef.Type type, String bankCode, String value, String requestId) {
        if (type == RecipientRef.Type.EMAIL) {
            throw new InvalidRecipientException("Only a phone number or a bank account can be linked.");
        }
        RecipientRef ref = recipientDirectory.normalize(type, bankCode, value);
        // Lock the wallet so two concurrent links cannot both pass the per-wallet limit.
        Wallet wallet = walletRepository
                .findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
        if (paymentAliasRepository.countByWallet(wallet.id()) >= MAX_ALIASES_PER_WALLET) {
            throw new RecipientLimitException(
                    "ALIAS_LIMIT_REACHED",
                    "You can link at most " + MAX_ALIASES_PER_WALLET + " phone numbers or accounts.");
        }
        PaymentAlias alias = paymentAliasRepository.insert(wallet.id(), ref);
        audit(userId, "PAYMENT_ALIAS_LINKED", alias, requestId);
        return alias;
    }

    @Transactional
    public void unlink(UUID userId, UUID aliasId, String requestId) {
        Wallet wallet = wallet(userId);
        PaymentAlias alias = paymentAliasRepository.findByWallet(wallet.id()).stream()
                .filter(a -> a.id().equals(aliasId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("ALIAS_NOT_FOUND", "Linked account not found."));
        paymentAliasRepository.delete(wallet.id(), aliasId);
        audit(userId, "PAYMENT_ALIAS_UNLINKED", alias, requestId);
    }

    private Wallet wallet(UUID userId) {
        return walletRepository
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));
    }

    private void audit(UUID userId, String action, PaymentAlias alias, String requestId) {
        // Masked value only: audit rows are visible to admins and must not hold full account numbers.
        String metadata = "{\"type\":\"" + alias.ref().type() + "\",\"display\":\""
                + JsonText.escape(recipientDirectory.display(alias.ref())) + "\"}";
        auditLogRepository.insert(new AuditLog(userId, action, "PAYMENT_ALIAS", alias.id(), requestId, metadata));
    }
}
