package com.example.wallet.shared.adapter.out.crypto;

import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.stream.Stream;

/** Reads keys from the configuration. Error messages name the setting and never quote its value. */
public final class EncryptionKeys {

    private EncryptionKeys() {}

    /** Base64 of exactly 32 bytes. */
    public static byte[] aes(String base64, String setting) {
        byte[] key = decode(base64, setting);
        if (key.length != 32) {
            throw new IllegalStateException(setting + " must be base64 of exactly 32 bytes");
        }
        return key;
    }

    /** Several of them, separated by commas; none when blank. */
    public static List<byte[]> aesList(String base64, String setting) {
        return split(base64).map(key -> aes(key, setting)).toList();
    }

    static byte[] master(String base64, String setting) {
        byte[] key = decode(base64, setting);
        if (key.length < 32) {
            throw new IllegalStateException(setting + " must be >= 32 bytes");
        }
        return key;
    }

    static List<byte[]> masterList(String base64, String setting) {
        return split(base64).map(key -> master(key, setting)).toList();
    }

    private static Stream<String> split(String text) {
        return Arrays.stream(text.split(",")).map(String::trim).filter(key -> !key.isEmpty());
    }

    private static byte[] decode(String base64, String setting) {
        try {
            return Base64.getDecoder().decode(base64.trim());
        } catch (IllegalArgumentException ex) {
            // Without the cause: its message can quote a character of the key.
            throw new IllegalStateException(setting + " must be base64");
        }
    }
}
