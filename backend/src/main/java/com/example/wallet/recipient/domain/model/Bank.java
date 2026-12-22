package com.example.wallet.recipient.domain.model;

import java.util.List;

/**
 * A Thai bank that recipients can be addressed by.
 *
 * @param code three-digit bank code (e.g. {@code 004})
 * @param accountLengths allowed account-number lengths in digits
 */
public record Bank(
        String code, String shortName, String nameTh, String nameEn, String color, List<Integer> accountLengths) {

    public Bank {
        accountLengths = List.copyOf(accountLengths);
    }

    public boolean acceptsAccountLength(int length) {
        return accountLengths.contains(length);
    }
}
