package com.example.wallet.recipient.application.usecase;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.identity.domain.model.UserProfile;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.recipient.application.port.out.BankCatalog;
import com.example.wallet.recipient.application.port.out.PaymentAliasRepository;
import com.example.wallet.recipient.domain.exception.InvalidRecipientException;
import com.example.wallet.recipient.domain.model.Bank;
import com.example.wallet.recipient.domain.model.PaymentAlias;
import com.example.wallet.recipient.domain.model.RecipientPreview;
import com.example.wallet.recipient.domain.model.RecipientRef;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.NameMasking;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** Validates and normalizes recipient addresses (email, PromptPay phone, bank account) and resolves them to users. */
@Service
public class RecipientDirectory {

    private static final Pattern SEPARATORS = Pattern.compile("[\\s-]");
    private static final Pattern THAI_MOBILE = Pattern.compile("0[689]\\d{8}");
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private final BankCatalog bankCatalog;
    private final PaymentAliasRepository paymentAliasRepository;
    private final WalletRepository walletRepository;
    private final UserRepository userRepository;

    public RecipientDirectory(
            BankCatalog bankCatalog,
            PaymentAliasRepository paymentAliasRepository,
            WalletRepository walletRepository,
            UserRepository userRepository) {
        this.bankCatalog = bankCatalog;
        this.paymentAliasRepository = paymentAliasRepository;
        this.walletRepository = walletRepository;
        this.userRepository = userRepository;
    }

    /** Validates the raw input and returns its normalized form. */
    public RecipientRef normalize(RecipientRef.Type type, String rawBankCode, String rawValue) {
        if (type == null || rawValue == null || rawValue.isBlank()) {
            throw new InvalidRecipientException("Recipient type and value are required.");
        }
        return switch (type) {
            case EMAIL -> {
                if (rawBankCode != null && !rawBankCode.isBlank()) {
                    throw new InvalidRecipientException("bankCode is only used with BANK_ACCOUNT.");
                }
                yield RecipientRef.email(rawValue.trim().toLowerCase(Locale.ROOT));
            }
            case PROMPTPAY_PHONE -> {
                if (rawBankCode != null && !rawBankCode.isBlank()) {
                    throw new InvalidRecipientException("bankCode is only used with BANK_ACCOUNT.");
                }
                yield new RecipientRef(type, null, normalizePhone(rawValue));
            }
            case BANK_ACCOUNT -> normalizeAccount(rawBankCode, rawValue);
        };
    }

    /** @throws ResourceNotFoundException {@code RECIPIENT_NOT_FOUND} if nobody owns the address */
    public ResolvedRecipient resolve(RecipientRef ref) {
        if (ref.type() == RecipientRef.Type.EMAIL) {
            User user = userRepository
                    .findByEmail(ref.value())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "RECIPIENT_NOT_FOUND", "Recipient '" + ref.value() + "' was not found."));
            Wallet wallet = walletRepository
                    .findByUserId(user.id())
                    .orElseThrow(
                            () -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Recipient wallet not found."));
            return new ResolvedRecipient(user, wallet.id(), ref, null);
        }
        // The message never echoes the number: lookups must not become a way to confirm who owns what.
        PaymentAlias alias = paymentAliasRepository
                .findByRef(ref)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "RECIPIENT_NOT_FOUND", "No wallet is linked to this phone number or account."));
        Wallet wallet = walletRepository
                .findById(alias.walletId())
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Recipient wallet not found."));
        User user = userRepository
                .findById(wallet.userId())
                .orElseThrow(() -> new ResourceNotFoundException("RECIPIENT_NOT_FOUND", "Recipient not found."));
        return new ResolvedRecipient(user, wallet.id(), ref, display(ref));
    }

    public RecipientPreview preview(ResolvedRecipient recipient) {
        RecipientRef ref = recipient.ref();
        String avatarUrl = userRepository
                .findProfileById(recipient.user().id())
                .map(UserProfile::avatarUrl)
                .orElse(null);
        return new RecipientPreview(
                ref.type(),
                ref.bankCode(),
                ref.maskedValue(),
                NameMasking.mask(recipient.user().fullName()),
                avatarUrl);
    }

    /** Masked label, e.g. {@code KBANK xxx-x-x4567-x} or {@code PromptPay 081-xxx-5678}. */
    public String display(RecipientRef ref) {
        return switch (ref.type()) {
            case EMAIL -> ref.value();
            case PROMPTPAY_PHONE -> "PromptPay " + ref.maskedValue();
            case BANK_ACCOUNT ->
                bankCatalog.find(ref.bankCode()).map(Bank::shortName).orElse(ref.bankCode()) + " " + ref.maskedValue();
        };
    }

    private static String normalizePhone(String rawValue) {
        String digits = SEPARATORS.matcher(rawValue.trim()).replaceAll("");
        if (digits.startsWith("+66")) {
            digits = "0" + digits.substring(3);
        } else if (digits.startsWith("66") && digits.length() == 11) {
            digits = "0" + digits.substring(2);
        }
        if (!THAI_MOBILE.matcher(digits).matches()) {
            throw new InvalidRecipientException("Enter a 10-digit Thai mobile number starting with 06, 08 or 09.");
        }
        return digits;
    }

    private RecipientRef normalizeAccount(String rawBankCode, String rawValue) {
        if (rawBankCode == null || rawBankCode.isBlank()) {
            throw new InvalidRecipientException("Select the recipient's bank.");
        }
        Bank bank = bankCatalog
                .find(rawBankCode.trim())
                .orElseThrow(() -> new InvalidRecipientException("Unsupported bank code."));
        String digits = SEPARATORS.matcher(rawValue.trim()).replaceAll("");
        if (!DIGITS.matcher(digits).matches()) {
            throw new InvalidRecipientException("Account numbers contain digits only.");
        }
        if (!bank.acceptsAccountLength(digits.length())) {
            String lengths = bank.accountLengths().stream().map(String::valueOf).collect(Collectors.joining(" or "));
            throw new InvalidRecipientException(bank.shortName() + " account numbers have " + lengths + " digits.");
        }
        return new RecipientRef(RecipientRef.Type.BANK_ACCOUNT, bank.code(), digits);
    }
}
