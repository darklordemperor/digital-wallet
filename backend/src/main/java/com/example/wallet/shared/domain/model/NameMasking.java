package com.example.wallet.shared.domain.model;

/** Masks a full name for display to other users: first word kept, later words reduced to their initial. */
public final class NameMasking {

    private NameMasking() {}

    public static String mask(String fullName) {
        String[] parts = fullName.trim().split("\\s+");
        StringBuilder out = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            int firstCodePoint = parts[i].codePointAt(0);
            out.append(' ').appendCodePoint(firstCodePoint).append("***");
        }
        return out.toString();
    }
}
