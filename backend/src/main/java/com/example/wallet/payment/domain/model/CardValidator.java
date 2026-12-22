package com.example.wallet.payment.domain.model;

import com.example.wallet.shared.domain.exception.InvalidInputException;
import java.time.YearMonth;

/** Validates credit card inputs without retaining PAN or CVV. */
public final class CardValidator {

    private CardValidator() {}

    public record ParsedCard(String brand, String last4) {}

    public static ParsedCard validateCardNumber(String rawNumber) {
        if (rawNumber == null) {
            throw new InvalidInputException("Card number is required.");
        }
        String digits = rawNumber.replaceAll("[\\s-]", "");
        if (!digits.matches("\\d{13,19}")) {
            throw new InvalidInputException("Card number must be 13 to 19 digits.");
        }
        if (!passesLuhn(digits)) {
            throw new InvalidInputException("Card number failed Luhn validation.");
        }
        String brand = detectBrand(digits);
        return new ParsedCard(brand, digits.substring(digits.length() - 4));
    }

    public static void validateExpiry(int expMonth, int expYear, YearMonth now) {
        if (expMonth < 1 || expMonth > 12) {
            throw new InvalidInputException("Expiry month must be between 1 and 12.");
        }
        int normalizedYear = expYear < 100 ? 2000 + expYear : expYear;
        YearMonth expiry = YearMonth.of(normalizedYear, expMonth);
        if (expiry.isBefore(now)) {
            throw new InvalidInputException("Card is expired.");
        }
    }

    public static void validateCvv(String rawCvv) {
        if (rawCvv == null || !rawCvv.trim().matches("\\d{3,4}")) {
            throw new InvalidInputException("CVV must be 3 or 4 digits.");
        }
    }

    public static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }

    private static String detectBrand(String digits) {
        if (digits.startsWith("4")) {
            return "VISA";
        }
        int prefix2 = Integer.parseInt(digits.substring(0, 2));
        int prefix4 = Integer.parseInt(digits.substring(0, 4));
        if ((prefix2 >= 51 && prefix2 <= 55) || (prefix4 >= 2221 && prefix4 <= 2720)) {
            return "MASTERCARD";
        }
        if (prefix4 >= 3528 && prefix4 <= 3589) {
            return "JCB";
        }
        throw new InvalidInputException("Unsupported card brand (use VISA, Mastercard, or JCB).");
    }

    private static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (doubleDigit) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }
}
