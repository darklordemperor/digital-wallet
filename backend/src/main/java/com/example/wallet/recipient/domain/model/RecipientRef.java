package com.example.wallet.recipient.domain.model;

import com.example.wallet.shared.domain.exception.InvalidInputException;
import java.util.Objects;

/**
 * How a sender addresses a recipient. {@code bankCode} is set only for {@link Type#BANK_ACCOUNT}. Values are expected
 * to be normalized (digits only, email lower-case) before they are stored or compared.
 */
public record RecipientRef(Type type, String bankCode, String value) {

    public enum Type {
        EMAIL,
        PROMPTPAY_PHONE,
        BANK_ACCOUNT
    }

    public RecipientRef {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(value, "value");
        if ((type == Type.BANK_ACCOUNT) != (bankCode != null)) {
            throw new InvalidInputException("bankCode is required for BANK_ACCOUNT and only for it");
        }
    }

    public static RecipientRef email(String email) {
        return new RecipientRef(Type.EMAIL, null, email);
    }

    /** Stable text form used in idempotency request hashes. */
    public String canonical() {
        return type == Type.BANK_ACCOUNT ? type + ":" + bankCode + ":" + value : type + ":" + value;
    }

    /** Masked form safe to show to a sender, e.g. {@code xxx-x-x4567-x} or {@code 081-xxx-5678}. */
    public String maskedValue() {
        return switch (type) {
            case EMAIL -> value;
            case PROMPTPAY_PHONE -> value.substring(0, 3) + "-xxx-" + value.substring(value.length() - 4);
            case BANK_ACCOUNT -> maskAccount(value);
        };
    }

    private static String maskAccount(String digits) {
        if (digits.length() == 10) {
            // Thai 10-digit layout XXX-X-XXXXX-X: show digits 6-9, as banking apps do.
            return "xxx-x-x" + digits.substring(5, 9) + "-x";
        }
        return "x".repeat(Math.max(0, digits.length() - 4)) + digits.substring(Math.max(0, digits.length() - 4));
    }
}
