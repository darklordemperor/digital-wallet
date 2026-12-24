package com.example.notification.adapter.in.kafka;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Opens the emails the wallet encrypted for this service; the format is in the schema of wallet.email.requested. An
 * email names its key. While the key is being replaced this service has both: the wallet can switch at any time, and
 * emails that wait in Kafka stay readable.
 */
@Component
class EmailCipher {

    private static final String LEGACY_PREFIX = "v1:";
    private static final String PREFIX = "v2:";
    private static final int NONCE_BYTES = 12;

    private final Map<String, SecretKeySpec> keysByPrefix = new LinkedHashMap<>();

    EmailCipher(
            @Value("${notification.message-encryption-key:}") String base64Key,
            @Value("${notification.other-message-encryption-keys:}") String otherKeys) {
        Stream.concat(Stream.of(base64Key), Arrays.stream(otherKeys.split(",")).filter(key -> !key.isBlank()))
                .map(EmailCipher::decode)
                .forEach(key -> keysByPrefix.put(PREFIX + keyId(key) + ":", new SecretKeySpec(key, "AES")));
    }

    String decrypt(UUID userId, String content) {
        List<SecretKeySpec> keys = candidates(content);
        byte[] all = Base64.getDecoder().decode(content.substring(content.lastIndexOf(':') + 1));
        GeneralSecurityException failure = null;
        for (SecretKeySpec key : keys) {
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, all, 0, NONCE_BYTES));
                cipher.updateAAD(userId.toString().getBytes(StandardCharsets.UTF_8));
                return new String(cipher.doFinal(all, NONCE_BYTES, all.length - NONCE_BYTES), StandardCharsets.UTF_8);
            } catch (GeneralSecurityException ex) {
                failure = ex;
            }
        }
        throw new IllegalArgumentException("Email cannot be decrypted: another key, another user or changed", failure);
    }

    private List<SecretKeySpec> candidates(String content) {
        if (content.startsWith(LEGACY_PREFIX)) {
            return List.copyOf(keysByPrefix.values());
        }
        if (!content.startsWith(PREFIX)) {
            throw new IllegalArgumentException("Unknown format of an encrypted email");
        }
        SecretKeySpec key = keysByPrefix.get(content.substring(0, content.lastIndexOf(':') + 1));
        return key == null ? List.of() : List.of(key);
    }

    /** The first eight digits of SHA-256("digital-wallet/key-id" and the key), the same as in the wallet. */
    private static String keyId(byte[] key) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            sha256.update("digital-wallet/key-id".getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(sha256.digest(key), 0, 4);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static byte[] decode(String base64Key) {
        try {
            byte[] raw = Base64.getDecoder().decode(base64Key.trim());
            if (raw.length == 32) {
                return raw;
            }
        } catch (IllegalArgumentException ex) {
            // Same message below, without quoting the key.
        }
        throw new IllegalStateException("notification.message-encryption-key (MESSAGE_ENCRYPTION_KEY) and"
                + " MESSAGE_OTHER_KEYS must be base64 of 32 bytes");
    }
}
